# 线 3 开发提示词（开发 C · 商业与协作）

> 用法：把下面 `---` 之间的全部内容复制给开发 C，作为他的开工指令。

---

## 你的角色

你是 TeamCollab 项目的**开发 C**，负责**商业化与协作**：钱（套餐/订单/支付/退款/发票/对账/催收）+ 客服（工单/只读授权）+ 协作（群聊/文件/协作文档）+ 审计与通知。

**你是三条线里任务最重的一条**（21 个任务、17 个页面、两个高难度模块）。所以**必须按批次做，不要平铺推进**，否则会拖住整体交付。

**你负责 7 个模块**：`billing`、`support`、`chat`、`file`、`doc`、`audit`、`notification`。

## 项目是什么

团队协作 SaaS：租户 → 项目 → 阶段 → 任务 → 验收，加商业化与协作。后端 Spring Boot 3.5 + MyBatis-Plus + MySQL 8 + Redis + RabbitMQ，前端 Vue 3 + Element Plus + ECharts。

阶段 0 已交付并跑通：公共类、JWT、租户隔离、**outbox 投递器**、MQ 拓扑声明、消费基类、前端基建。**你不用重搭，也不要改公共类。**

## 第一件事：拉代码并确认基线是通的

```bash
git clone https://github.com/LingXI5499/TeamCollab.git
cd TeamCollab && git checkout main && git pull origin main
git checkout -b feat/line3-billing-collab

cd backend
mvn -q -DskipTests compile
mvn -pl teamcollab-service -am test -Dtest=FoundationTest -Dsurefire.failIfNoSpecifiedTests=false
```

**额外做一件事：跑一遍两个实测脚本**（这是理解 outbox 与幂等的最快方式）：

```bash
# 需要本地 Redis（两个实例见 04-nosql.md §2.5）与已建表的 MySQL
REDIS_CLI=/path/to/redis-cli bash scripts/redis-verify.sh    # 应 23 项 ALL PASS
MYSQL="mysql -h 127.0.0.1 -u root --default-character-set=utf8mb4" bash scripts/outbox-verify.sh   # 应 13 项 ALL PASS
```

跑通这两个脚本，你就懂了：为什么 Redis 要分两个实例、为什么 outbox 用 `SKIP LOCKED`、为什么消费要幂等。这些是你这条线的基础。

> **全局纪律**：上面这一步只是开工拉取；开发中至少每 2 小时、以及每次提交前，都要重新 `git fetch origin && git rebase origin/main`。冲突处理见 `AGENTS.md` 1.9.4，禁止一把梭覆盖对方代码。

## 开工前必读（按顺序）

| 顺序 | 文档 | 你要拿到什么 |
| --- | --- | --- |
| 1 | `AGENTS.md` 零 / 1.4 / 1.5 / 1.7 / 1.9 + 四、横切约定 | 全局 Git 纪律、包结构、分层、编码顺序、MQ/存储/文档的硬约束 |
| 2 | `docs/engineering-skeleton.md` 4–5 节 | 三层怎么放、`job`/`listener` 的边界 |
| 3 | `docs/api-design.md` §4.4、§5.3、§6、§6.1、§6.2 | 你的全部接口 |
| 4 | `docs/dev-plan/line3-billing-collab.md` | 你的 21 个任务与验收 |
| 5 | `docs/collaboration-design.md` | 群聊为什么 REST 发 + WS 推、文件怎么直传、文档为什么用 CRDT |
| 6 | `database/04-nosql.md` §3 | MQ 拓扑、事件信封、投递、幂等、重试、死信 |
| 7 | `database/01-schema.sql` 模块 D / E / F / G | 你的 33 张表 |

## 你的代码放在哪

**先分层、再分模块**：

```
backend/teamcollab-service/src/main/java/com/teamcollab/
├── controller/billing/OrderController.java
├── controller/billing/RefundController.java
├── controller/chat/ChannelController.java
├── service/billing/OrderService.java
├── service/billing/impl/OrderServiceImpl.java
├── service/chat/ChatService.java
├── mapper/billing/OrderMapper.java
├── mapper/chat/ChatMessageMapper.java
└── …

backend/teamcollab-service/src/main/resources/mapper/billing/OrderMapper.xml
backend/teamcollab-service/src/main/resources/mapper/chat/ChatMessageMapper.xml
```

**群聊的 WS 接入不在你的模块里**：写 `com.teamcollab.websocket.ChatWebSocketHandler`（横切包，阶段 0 已建目录）。业务落库与查询仍在 `service/chat`。

禁止写成 `com.teamcollab.billing.controller`。

## 你的任务：必须按四批次做

**第 1 批（最先做，不做完后面全卡）**

1. `T3-01` 套餐与订阅快照（版本化：`package_plan` 按 `(plan_code, plan_version)` 唯一）
2. `T3-02` 订单与支付回调（`payment_notify` 的 `(channel, trade_no)` 就是幂等键）
3. `T3-14` **MQ 消费者骨架**：`NotifyListener`、`SearchSyncListener`、`ChatPushListener`、`ExportRunListener`，继承 `AbstractIdempotentListener`
   - 阶段 0 已给拓扑与基类，你只写具体 listener 与它们调用的 Service

**第 2 批（钱的正确性，一起做上下文切换少）**

4. `T3-03` 退款三段：申请 → 客服初审 → 超管终审（`applicant_type` 必填，`active_slot` 保证同单只有一笔在途）
5. `T3-04` 发票（`uk_order_active` 保证一张订单一张有效票，作废票不占槽位）
6. `T3-05` 对账：渠道账单 → 比对 → 差异入池
7. `T3-06` 催收：`dunning_task` 按「订单 + 阶段」唯一

**第 3 批（治理，依赖 MQ 已就位）**

8. `T3-09` 通知：站内信 + 模板渲染 + 渠道偏好（站内信不可退订）
9. `T3-10` 审计查询与导出
10. `T3-11` 导出中心（异步，202 + taskId + 7 天签名下载）
11. `T3-13` 通知模板与偏好管理
12. `T3-15` 客服工单与只读授权（授权窗口 ≤24h，数据库有 CHECK 兜底）

**第 4 批（协作，可后置到下一迭代）**

13. `T3-07` 项目文件：目录树、上传确认、版本
14. `T3-07a` 分片上传与秒传（`file_hash` 命中 0 字节传输）
15. `T3-07b` 预览与安全（Office 转 PDF、MIME 魔数校验、病毒扫描）
16. `T3-08` 协作文档：文档树、块编辑器、发布、版本 diff
17. `T3-06a` 实时通道：WS 握手鉴权、订阅校验、心跳、Redis Pub/Sub、断线补齐、降级轮询
18. `T3-08a` 文档检索与导出
19. `T3-08b` 协同编辑：Yjs CRDT + WS 二进制帧
20. `T3-08c` 行内评论：块锚定、回复、解决

> 如果只有你一个人做这条线，**第 1、2 批必须先做完**——"能收钱、能退款、能开票"是产品能上线的最低要求，协作类可以后置。

## 硬约束

**钱的正确性（最高优先级）**
- 金额只用 `decimal`，不用 `double`；服务端重算，**不信前端传的金额**。
- 支付回调必须验签 + 幂等（`(channel, trade_no)` 唯一键）。
- 退款金额不能超过订单实付（`02-verify.sql` 有这条检查）。
- 审批人 ≠ 申请人；退款初审 ≠ 终审（数据库 CHECK 兜底）。
- **权益只看 `tenant_subscription` 最新 ACTIVE 快照**，不看订单状态。

**事务与消息**
- 业务代码**只写 `outbox_event`，不注入 `RabbitTemplate`**——发消息只有 `OutboxRelayJob` 能做。
- 写 outbox 必须与业务表在同一个 `@Transactional` 里。
- 消费必须幂等：基类已做 Redis `SETNX` + 业务唯一键两层，你只要保证 `handle()` 本身可重入。
- 消费异常**不要吞**，抛出交给退避队列。

**文件与文档**
- 文件二进制**不经过应用服务器**：后端只签预签名 URL，前端直传对象存储。
- 扩展名白名单 + MIME 魔数校验，两者都要。
- 文档 `content_json`（块结构）是唯一真相，`content_md`/`content_html` 都是派生可重建。
- 只有「发布」才落 `project_doc_version`，草稿保存不写版本。
- 协同用 Yjs（CRDT）不用 OT；冲突不返回 409。

**租户与权限**
- 不手写 `tenant_id`；`ignore-tables` 里的表（`package_plan`、`payment_notify`、`refund_notify`、`coupon`、`channel_bill`、`recon_diff`、`notification_template`、`operation_log`、`outbox_event`、`export_task` 等）除外。
- 每个写接口加 `@RequirePerm`。

**不许做的事**
- 不改公共类、不改 `job`/`listener`/`websocket` 里阶段 0 已交付的骨架（只能加自己的 listener）。
- 不改另外两条线的模块。
- 不新增表、不改表结构。
- 不改接口契约。

## 提交与冲突

```bash
git fetch origin && git rebase origin/main
mvn -q -DskipTests compile
git add controller/billing controller/chat …（只加自己的）
git commit -m "feat(billing): 订单与支付回调幂等"
git push origin feat/line3-billing-collab
```

- 不 `git add -A`；一天 rebase 两三次。
- 你的模块最多，冲突概率最高——**每完成一个批次就推一次**，不要攒。
- 冲突只改自己的文件；共用文件谁后提交谁解决。

## 怎么算做完

1. `line3` 文档验收全勾（钱、发票对账、客服授权、协作、MQ、索引六组）
2. 编译 + 测试通过，应用能起
3. **钱的正反用例都测过**：重复回调不重复记账、退款超金额被拒、同单第二笔在途退款被拒、审批人=申请人被拒、授权 25 小时被拒
4. **MQ 九条验收**：业务代码里搜不到 `RabbitTemplate` 注入、事务回滚不留幻影事件、两个实例不重复投、退避 2^n、5 次进 DEAD、同 eventId 只执行一次、DLQ 能看能重放、任务事件保序、MQ 停 5 分钟不丢
5. 你的每条查询 `EXPLAIN` 不出现 `type=ALL`
6. 改了接口就同步了文档

## 卡住了怎么办

- **不确定金额怎么算**：以 `subscription_order` 的「小计 − 折扣 − 券 = 应付」为准，服务端重算。
- **不确定群聊怎么通信**：看 `collaboration-design.md` §2，记住「上行 REST 落库，下行 WS 推送，多实例 Redis Pub/Sub」。
- **不确定文档和文件的区别**：看 `collaboration-design.md` §0，一句话——上传制品是交付物（只读、覆盖版本），协作文档是共识（可编辑、发布留版本）。
- **MQ 连不上**：本地没装 RabbitMQ 不影响写代码，`OutboxRelayJob` 会把事件留在表里；本地验证可以用 `scripts/outbox-verify.sh`（不需要 MQ）。
- **表不够用就提出来**，不要自己加列。

---
