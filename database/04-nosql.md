# TeamCollab 非关系型存储设计

> 关系型是唯一真相源（81 张表，见 `01-schema.sql`）。本文件只说明**哪些数据不该放 MySQL、放哪里、怎么保证一致**。
> 原则：钱、权限、审批、审计只在 MySQL 内闭环；非关系型只承担「临时态、消息、检索、大对象」。
> **实测状态**：Redis 双实例（23 项）与 outbox 投递（13 项）已真机验证，见 `docs/runtime-verification.md`；RabbitMQ 因环境无 Docker/无 Erlang 未实测，配置能力见该文件 §4。

## 一、分库判据

| 判据 | MySQL | MongoDB | Redis | Elasticsearch | 对象存储 |
| --- | --- | --- | --- | --- | --- |
| 结构 | 强 schema、字段稳定 | 半结构化、字段常变 | key → 简单值 | 文档 + 倒排索引 | 二进制 |
| 事务 | 多表 ACID | 单文档原子 | 单 key 原子 | 无 | 无 |
| 查询 | JOIN、复杂条件 | 按聚合根整体取 | 按 key 点查 | 全文/聚合 | 按 key 取 |
| 生命周期 | 长期、需审计 | 长期、按会话增长 | 短时、TTL 过期 | 长期、可重建 | 长期 |
| 典型 | 订单、任务、RBAC、审批 | 会话、消息、审计归档 | 会话态、幂等、锁、缓存 | 任务搜索、审计检索 | 附件、发票 PDF |

**一句话**：要和其他表一起事务提交、要 JOIN、要审计的放 MySQL；跟着聚合根整体读写、结构多变的放 MongoDB；读多写多、可丢、要 TTL 的放 Redis；要全文检索的进 ES；二进制进对象存储。

## 二、Redis（第一阶段就要有）

key 统一前缀 `tc:{env}:`，`{env}` 取 `dev|test|prod`，便于同实例多环境隔离。

### 2.1 认证与会话

| Key | 类型 | TTL | 用途 | 失效 |
| --- | --- | --- | --- | --- |
| `tc:auth:refresh:{principalType}:{id}` | String | 30d | Refresh Token（`U` 用户 / `A` 平台账号） | 登出、改密、轮换即删 |
| `tc:auth:jwt:blacklist:{jti}` | String | = JWT 剩余有效期 | 主动登出后的 access token 黑名单 | 到期自动清 |
| `tc:auth:2fa:{principalType}:{id}` | String | 5m | 已过密码、待验 TOTP 的中间态 | 验证成功即删 |
| `tc:auth:fail:{account}` | String | 15m | 连续失败次数，≥5 锁定 | 登录成功清零 |
| `tc:auth:code:{scene}:{account}` | String | 10m | 邮箱/短信验证码 | 用过即删 |

### 2.2 权限缓存（RBAC 三层）

| Key | 类型 | TTL | 用途 |
| --- | --- | --- | --- |
| `tc:rbac:perm:P:{adminId}` | Set | 30m | 平台账号权限码集合 |
| `tc:rbac:perm:T:{tenantId}:{memberId}` | Set | 30m | 团队成员权限码集合（并集） |
| `tc:rbac:perm:J:{projectId}:{memberId}` | Set | 30m | 项目内权限码集合，**不跨项目叠加** |
| `tc:rbac:menu:P:{roleId}` | String(JSON) | 30m | 平台角色菜单树 |
| `tc:rbac:menu:T:{tenantId}:{roleId}` | String(JSON) | 30m | 团队角色菜单树 |
| `tc:rbac:ver:{tenantId}` | String | 无 | 权限版本号，角色/菜单变更 +1，用于批量失效 |

失效策略：任何角色、角色权限、角色菜单、成员角色变更 → `INCR tc:rbac:ver:{tenantId}`，读缓存时比对版本号，不一致则重建。**缓存只用于提速，接口鉴权永远回源校验权限码**。

### 2.3 并发控制与幂等

| Key | 类型 | TTL | 用途 |
| --- | --- | --- | --- |
| `tc:idem:{biz}:{key}` | String | 24h | 下单、支付回调、提交任务、退款申请的幂等键 |
| `tc:lock:refund:{orderNo}` | String | 30s | 同一订单退款串行化（库内还有 `uk_order_active` 兜底） |
| `tc:lock:task:{taskId}` | String | 10s | 提交/验收/延期互斥 |
| `tc:lock:seat:{tenantId}` | String | 10s | 席位增减串行化，防超卖 |
| `tc:rate:api:{tenantId}:{path}` | String | 1m | 租户级接口限流（套餐 `api_limit`） |
| `tc:rate:ticket:{memberId}` | String | 1h | 工单提交频率限制，防刷 |

### 2.4 业务临时态

| Key | 类型 | TTL | 用途 |
| --- | --- | --- | --- |
| `tc:online:{tenantId}:{memberId}` | String | 30s | 在线状态，心跳续期 |
| `tc:unread:{tenantId}:{memberId}` | Hash | 7d | 各会话未读数，`field=conversationId` |
| `tc:grant:{grantId}` | Hash | = `effective_to` | 客服只读授权缓存，到期即失效（库内状态由定时任务兜底） |
| `tc:sla:{ticketId}` | String | = `resolve_due_at` | 工单 SLA 计时，到期触发升级 |
| `tc:cache:plan:{planCode}` | String(JSON) | 1h | 套餐权益快照 |
| `tc:cache:sub:{tenantId}` | String(JSON) | 5m | 当前生效订阅（`tenant_subscription` 最新 ACTIVE） |

> 席位计数不用 Redis 做真相源：`tenant.seat_used` 是权威值，Redis 锁只防并发写冲突。

### 2.5 部署形态与内存策略

**关键前提：`maxmemory-policy` 是实例级配置，不是 db 级。** 所以不能靠 `SELECT 1/2` 隔离"可淘汰的缓存"和"不可淘汰的会话态"——必须拆成两个实例。

| 实例 | 用途 | `maxmemory-policy` | 理由 |
| --- | --- | --- | --- |
| `redis-cache` | RBAC 权限/菜单、套餐快照、订阅快照 | `allkeys-lru` | 丢了能回源重建，允许淘汰 |
| `redis-state` | refresh token、幂等键、分布式锁、限流计数 | `noeviction` + 内存告警 | 丢了用户被踢下线、幂等失效，宁可写入报错也不能静默丢 |

| 阶段 | 形态 | 触发条件 |
| --- | --- | --- |
| 一期 | 两个单实例，AOF `everysec` | 上线即需要 |
| 二期 | 各加一从 + 哨兵（自动故障转移） | 单点故障不可接受时 |
| 三期 | Cluster（3 主 3 从） | 单实例内存 > 16GB 或 QPS > 5 万 |

> 双实例策略已实测：同样 9000 条 1KB 数据，`state` 报 3311 次 OOM 且零淘汰，`cache` 零 OOM 且淘汰 3311 条（`runtime-verification.md` §2.1）。

持久化取舍：AOF `everysec` 最坏丢 1 秒写入。**能接受**，因为 Redis 里没有不可重建的数据——token 丢了重新登录，幂等键丢了有数据库唯一键兜底。

### 2.6 缓存三件套

| 问题 | 现象 | 本项目做法 |
| --- | --- | --- |
| **穿透** | 查一个不存在的 key，每次都打到 MySQL | 权限码是固定集合（79 条），用布隆过滤器挡；业务查询回填空值 `""`，TTL 60s |
| **击穿** | 热点 key 过期瞬间，并发全打到 MySQL | 热点是 `tc:cache:sub:{tenantId}`：用 `SETNX` 互斥重建，拿不到锁的等 50ms 重读 |
| **雪崩** | 大量 key 同一时刻过期 | TTL 加 ±10% 随机抖动；RBAC 缓存根本不用 TTL 到期，靠 `tc:rbac:ver` 版本号失效 |

**RBAC 缓存为什么不靠 TTL**：权限变更后要立刻生效，等 30 分钟 TTL 到期是不可接受的。所以写操作 `INCR tc:rbac:ver:{tenantId}`，读时比对版本，不一致立即重建。TTL 只是兜底（30m），不是生效机制。

### 2.7 大 key 与热 key

| 类型 | 风险 | 本项目约束 |
| --- | --- | --- |
| 大 key | `HGETALL` 阻塞主线程；删除时卡顿 | `tc:unread:{tenantId}:{memberId}` 单 Hash 不超过 1000 field，超了按 `conversationId` 取模拆分；单 key 值不超过 100KB |
| 热 key | 单分片打满 | `tc:rbac:ver:{tenantId}` 被所有请求读，加本地 Caffeine 缓存 1s，减少 Redis 访问 |
| 危险命令 | 阻塞全库 | 生产禁用 `KEYS *`、`FLUSHALL`、`FLUSHDB`；用 `SCAN` 替代 `KEYS` |

巡检：`redis-cli --bigkeys` 每周一次；`--hotkeys` 需开 LFU 策略，按需。

### 2.8 Redis 不可用时的降级

这是"Redis 只做加速"这条原则的验收标准——**Redis 挂了，系统变慢但不崩。**

| 依赖 | 降级方案 | 是否可接受 |
| --- | --- | --- |
| RBAC 权限缓存 | 跳过缓存直接查 MySQL（三层 join，约 20ms） | 可接受，只是变慢 |
| refresh token | 无法刷新 → 用户需重新登录 | 用 access token 2h 有效期兜住 |
| 分布式锁 | 退化为 `SELECT ... FOR UPDATE` | 可接受 |
| 幂等键 | 退化为数据库唯一键（`uk_idem`、`uk_order_active`） | 完全等价 |
| 限流 | 退化为单实例本地令牌桶 | 精度下降，仍能防洪 |
| 验证码 | 退化为数据库 `verification_code` 表 | 可接受 |
| 群聊未读数 | 实时 `COUNT` 计算 | 变慢，正确性不变 |

结论：**所有 Redis 数据都有 MySQL 回源路径**。这是设计要求，不是巧合——任何"只在 Redis 里有"的数据都不允许存在。

## 三、消息队列（RabbitMQ 3.13）

### 3.1 选型：为什么不是 Kafka

| 维度 | RabbitMQ | Kafka | 本项目要哪个 |
| --- | --- | --- | --- |
| 吞吐 | 万级/秒 | 百万级/秒 | 日均事件 10 万级，万级足够 |
| 路由能力 | 强（topic/direct/header，灵活绑定） | 弱（只有 topic 分区） | 需要按 `domain.aggregate.event` 分发到不同队列 |
| 延迟消息 | 插件支持 | 不支持（需自建） | 催收、SLA 升级需要 |
| 消息回放 | 不支持（消费即删） | 支持（按 offset 重放） | 不需要回放 |
| 运维成本 | 轻（一个 Erlang 应用） | 重（ZK/KRaft + 分区管理） | 团队规模小，选轻的 |

**换 Kafka 的触发条件**：日均事件 > 500 万，或需要按时间点重放历史事件。当前不需要。

### 3.2 拓扑：两个 Exchange + 六个队列

```
                        ┌──────────────┐
  业务代码写 outbox ──> │ tc.biz       │ topic exchange
  （同本地事务）        │              │
                        └──────┬───────┘
             ┌────────────┬────┴────┬────────────┬──────────────┐
        q.notify    q.search.sync  q.audit.archive  q.chat.push  q.export.run
             │            │            │              │            │
       通知消费者     ES 同步       Mongo 归档      WS 推送      跑导出
```

| 队列 | 绑定的 routing key | 消费者做什么 | 幂等键 |
| --- | --- | --- | --- |
| `q.notify` | `*.notification.*` | 渲染模板、查偏好、发站内信/邮件/SMS | `notification.uk_event_receiver` |
| `q.search.sync` | `task.*.*`、`doc.*.*` | 写/更新 ES 文档 | ES 文档 `_id = eventId 去重后的 bizId` |
| `q.audit.archive` | `audit.*.*` | 按 `audit_days` 归档到 Mongo | `outbox_event.event_id` |
| `q.chat.push` | `chat.message.created` | 转 Redis Pub/Sub 广播到各实例 | `chat_message.uk_client_msg` |
| `q.export.run` | `export.requested` | 执行导出、落 `export_task` | `export_task.status` 状态机 |
| `q.webhook` | `tenant.*.*` | 第三方回调（预留，一期不启用） | 外部系统自定 |

**routing key 规则**：`{domain}.{aggregate}.{event}`，全小写。例：`task.task.submitted`、`chat.message.created`、`billing.order.paid`。

### 3.3 事件信封（消息体规范）

```json
{
  "eventId": "1893746285012348928",
  "eventType": "TASK_SUBMITTED",
  "routingKey": "task.task.submitted",
  "tenantId": 1,
  "aggregateType": "TASK",
  "aggregateId": "96",
  "occurredAt": "2026-12-01T12:08:14+08:00",
  "version": 1,
  "traceId": "a1b2c3d4",
  "payload": { "taskId": 96, "assigneeId": 12, "verifierId": 21 }
}
```

四条硬规则：
1. **payload 不含二进制、不含大字段**（描述最多 500 字，正文走 `detail_url` 或对象存储 key）。
2. **payload 不含敏感明文**：手机号脱敏为 `138****8000`，身份证只存后 4 位。
3. **单条消息 < 64 KB**，超了说明建模错了，改传引用。
4. **`version` 是事件 schema 版本**，加字段不升版本，删改字段必须升版本并双写一个发布周期。

### 3.4 投递：outbox 扫表，不用 CDC

本地事务与消息发送不能同时保证，二选一：XA（重、慢、多数中间件不支持）或 outbox（最终一致）。选 outbox。

**为什么不用 Debezium 读 binlog**：多一个 Kafka Connect 集群、多一套运维、需要开 `ROW` 格式 binlog 并处理 schema 演进。本项目日均 10 万事件，扫表完全够。

```sql
-- 投递器每 500ms 执行一次，批量 200 条；SKIP LOCKED 让多实例安全并发
SELECT id, event_id, routing_key, payload, retry_count
FROM outbox_event
WHERE status = 'PENDING'
  AND (next_retry_at IS NULL OR next_retry_at <= NOW())
ORDER BY id
LIMIT 200
FOR UPDATE SKIP LOCKED;
```

| 环节 | 做法 |
| --- | --- |
| 发送 | `rabbitTemplate.convertAndSend` + **publisher confirm**（`CorrelationData` 回调） |
| 成功 | 置 `SENT` + 写 `sent_at` |
| 失败 | `retry_count + 1`，`next_retry_at = NOW() + 2^n 秒`（2/4/8/16/32） |
| 耗尽 | `retry_count >= 5` 置 `DEAD`，不删除，等人工 |
| 清理 | `SENT` 记录保留 7 天后物理删除（有归档需求则写 Mongo）；`DEAD` 保留 30 天 |
| 兜底 | 每小时扫一次 `status='PENDING' AND create_time < NOW()-5min`，防投递器崩溃漏单 |

> 并发取数已实测：三个投递器实例同时扫表，分别取到 51-54 / 55-58 / 59-60，不重不漏（`runtime-verification.md` §3.1）。

**关键点**：`outbox_event` 与业务表在**同一个本地事务**里写，所以"业务成功但消息没发"不会发生；"消息发了但业务回滚"也不会发生（消息随事务一起回滚）。

### 3.5 消费幂等（三层防护）

RabbitMQ 是 at-least-once，重复投递一定会发生（网络抖动、ack 丢失、消费者重启）。三层挡：

| 层 | 手段 | 覆盖场景 |
| --- | --- | --- |
| 1 | Redis `SETNX tc:mq:consumed:{consumer}:{eventId}`，TTL 7d | 绝大多数重复，一次 Redis 调用即挡 |
| 2 | 业务表唯一键（`notification.uk_event_receiver`、`chat_message.uk_client_msg`） | Redis 不可用时的兜底 |
| 3 | 消费逻辑本身幂等（UPSERT / 状态机只允许单向流转） | 前两层都失效时的最后防线 |

**顺序很重要**：先查 Redis，再进业务。反过来会出现"业务已执行、Redis 标记失败"的重复。

### 3.6 重试与死信

```
消费失败
  ├─ 本地立即重试 3 次（100ms / 500ms / 2s，仅限瞬时错误如连接超时）
  ├─ 仍失败 → nack 不重新入队 → 投到 tc.retry exchange
  │            TTL 队列 30s / 5m / 30m，到期经 DLX 回到原队列
  └─ 3 轮后仍失败 → 进 q.*.dlq（死信队列），保留 7 天
```

| 配置 | 值 | 说明 |
| --- | --- | --- |
| `x-message-ttl` | 30000 / 300000 / 1800000 | 三级退避 |
| `x-dead-letter-exchange` | `tc.biz` | 回到原 exchange |
| `x-dead-letter-routing-key` | 原 routing key | 保持路由不变 |
| DLQ 保留 | 7 天 | 超期丢弃，但写 `operation_log` 留痕 |

死信处理：超管后台可查看 DLQ 消息体与失败原因，**只允许单条重放**，不提供批量重放——批量重放往往把下游再打挂一次。

### 3.7 顺序性

只有部分事件需要保序：

| 场景 | 是否保序 | 做法 |
| --- | --- | --- |
| 任务状态流转（SUBMITTED → VERIFIED） | **必须** | `x-single-active-consumer=true`，同一队列单消费者串行 |
| 订单支付（PAID → REFUNDED） | **必须** | 同上；且业务侧用状态机拒绝倒退 |
| 群聊消息 | 不需要 | 客户端按落库 `id` 排序，MQ 顺序无关 |
| ES 索引同步 | 不需要 | 以最新 `update_time` 覆盖，旧消息到达会被新消息覆盖 |

代价：单消费者会限制吞吐。所以只对 `q.notify`（含任务事件）开这个开关，`q.search.sync` 保持并发。

### 3.8 延迟消息：催收为什么不用延迟队列

`dunning_task` 有 `next_run_at`，用**定时扫表**而不是延迟队列：

| 方案 | 优点 | 缺点 |
| --- | --- | --- |
| 延迟队列 | 精确到秒 | 运营改不了、跳不了；消息在队列里看不见；改期要删消息重建 |
| 定时扫表（选这个） | 可查、可改、可跳过、可人工干预 | 精度 1 分钟 |

催收场景恰恰需要"运营说这次先别催"——延迟队列做不到。量级只有几百条/天，扫表成本可忽略。

延迟队列只用于**短时且不可干预**的场景，如"下单 5 分钟后检查支付结果"。

### 3.9 积压、监控与降级

| 指标 | 告警阈值 | 处理 |
| --- | --- | --- |
| 队列深度 | > 10000 持续 5 分钟 | 先扩消费者实例（无状态，直接加），再查下游 |
| 消费耗时 P99 | > 1s | 查 SQL 或外部调用，不要在消费者里做重活 |
| DLQ 增长 | > 0 即告警 | 每条死信都要人看，不能当噪音 |
| outbox 积压 | `PENDING` > 5000 | 投递器挂了或 MQ 连不上 |

**MQ 不可用**：outbox 继续累积不丢，恢复后自动补投。通知降级为只写站内信、不发邮件短信。这是 outbox 模式最大的好处——**MQ 短暂不可用不会丢事件**。

### 3.10 与 Redis Pub/Sub 的分工（群聊为什么两步走）

```
发消息 REST → 落 MySQL → 同事务写 outbox
                              ↓ 投递器
                        q.chat.push 消费
                              ↓
                    Redis Pub/Sub（广播到所有实例）
                              ↓
                    各实例 WS 推给本地订阅者
```

| | MQ（RabbitMQ） | Redis Pub/Sub |
| --- | --- | --- |
| 可靠性 | 持久化 + ack + 重试 | **不持久化，订阅者掉线即丢** |
| 拓扑 | 队列绑定，点对点消费 | 广播，所有订阅者都收到 |
| 用途 | 保证"每个消费组收到一次" | 保证"所有实例立刻知道" |

**为什么要两步**：只用 Pub/Sub，实例重启那几秒的消息就丢了；只用 MQ，消息只被一个实例消费，其他实例上的用户收不到。所以 MQ 负责"至少一次送到消费组"，Pub/Sub 负责"广播到每个实例"。

**Pub/Sub 丢消息可接受**：客户端重连后按 `afterId` 拉增量补齐（见 `collaboration-design.md` §2），所以不需要为 Pub/Sub 做持久化。

## 四、MongoDB（第二阶段：IM 与审计归档）

关系型存消息会让 `message` 表爆炸且 JOIN 沉重；消息天然是「按会话整体读、结构多变」。

### 4.1 `conversation`（会话）

```js
{
  _id: ObjectId,
  tenantId: 1,
  type: "GROUP_ALL" | "GROUP_PROJECT" | "DIRECT",
  name: "星舟科技全员群",
  projectId: null,
  members: [{ memberId: 12, role: "OWNER", joinedAt: ISODate }],
  announcement: { text: "…", editorId: 12, updatedAt: ISODate },
  lastMessage: { text: "收到", senderId: 12, at: ISODate },
  createdAt: ISODate, updatedAt: ISODate
}
// 索引：{tenantId:1,type:1} / {tenantId:1,projectId:1} / {"members.memberId":1}
```

### 4.2 `message`（消息）

```js
{
  _id: ObjectId,
  tenantId: 1,
  conversationId: ObjectId,
  senderId: 12,
  senderName: "林知远",           // 冗余，避免回查
  type: "TEXT" | "FILE" | "SYSTEM" | "ANNOUNCEMENT",
  content: "设计稿已上传",
  file: { key: "tenant/1/task/9/uuid.fig", name: "v2.fig", size: 204800 },
  mentions: [18, 23],
  replyTo: ObjectId,
  createdAt: ISODate
}
// 索引：{conversationId:1,createdAt:-1} 分页 / {mentions:1} @我
// 分片键：{tenantId:1, conversationId:1}
```

### 4.3 `conversation_state`（会话私有态）

```js
{ _id, tenantId, conversationId, memberId, lastReadAt, pinned, muted, updatedAt }
// 索引：{tenantId:1, memberId:1, updatedAt:-1}
```

### 4.4 `operation_log_archive`（审计冷归档）

MySQL `operation_log` 只保留套餐 `audit_days`（7/90/180/365 天），到期数据按月归档到 MongoDB，供超管按租户/动作/时间检索；归档后 MySQL 侧仅留摘要行，**归档集合只读、不提供删除接口**。

```js
{ _id, tenantId, actorType, actorId, action, objectType, objectId,
  before: {}, after: {}, result, ip, traceId, createdAt, archivedAt }
// 索引：{tenantId:1,createdAt:-1} / {action:1,createdAt:-1} / {traceId:1}
```

## 五、Elasticsearch（第三阶段：检索）

数据量到千万级或多字段模糊检索时再引入，先用 MySQL 索引 + `LIKE` 兜住。

| 索引 | 来源 | 用途 | 同步 |
| --- | --- | --- | --- |
| `tc_task_v1` | `task` + `task_comment` | 任务全文搜索、跨项目检索、按标签/负责人聚合 | 任务变更事件 → MQ → 消费者写 ES |
| `tc_oplog_v1` | `operation_log` | 审计检索、按动作/人/时间聚合、异常发现 | 审计事件异步投递，允许分钟级延迟 |

索引按 `tenant_id` 做 routing，检索时必须带租户过滤，禁止跨租户查询。

## 六、对象存储（OSS / MinIO）

附件二进制不进库，`attachment.object_key` 存路径：

```
tenant/{tenantId}/{bizType}/{bizId}/{uuid}.{ext}
tenant/{tenantId}/invoice/{invoiceNo}.pdf
```

- 上传：服务端签发直传凭证，限制 MIME 与大小（按套餐 `storage_gb` 配额）
- 下载：服务端签名 URL，有效期 5 分钟，禁止 bucket 公开
- 图片：走 CDN + 缩略图参数；删除只做逻辑删除，物理清理由生命周期规则执行

## 七、跨库一致性

| 场景 | 涉及 | 方案 |
| --- | --- | --- |
| 开通/邀请接受 | MySQL `tenant` + `tenant_member` + `tenant_role` | 同库本地事务 |
| 支付回调 | MySQL `payment_notify` + `subscription_order` + `tenant_subscription` | 同库事务 + `(channel,trade_no)` 幂等 + 行锁 |
| 退款 | MySQL `refund_order` + `subscription_order` + `invoice` | 同库事务 + `uk_order_active` 防并发 + 三方分离 |
| 任务完成 | MySQL `task` → ES / 通知 | 事务提交后写 `outbox_event`，消费者投递，失败重试 |
| 发消息 | MongoDB `message` → Redis 未读 | 先写 Mongo，再发事件更新 Redis；失败由补偿任务重算 |
| 权限变更 | MySQL RBAC → Redis 缓存 | 事务提交后 `INCR rbac:ver`，缓存自然失效 |
| 授权过期 | Redis `tc:grant` ↔ MySQL `support_grant` | Redis TTL 到期即失效；MySQL 由定时任务置 `EXPIRED` |
| 审计归档 | MySQL `operation_log` → MongoDB | 按 `audit_days` 定时归档，归档成功才删热数据 |
| 事件投递 | MySQL `outbox_event` → RabbitMQ | 投递器扫表 + publisher confirm；失败指数退避，5 次后置 `DEAD` |
| 消费重复 | RabbitMQ → 业务表 | 三层幂等：Redis `SETNX` → 业务唯一键 → 状态机单向流转 |
| 群聊推送 | RabbitMQ `q.chat.push` → Redis Pub/Sub → WS | MQ 保"消费组收到一次"，Pub/Sub 保"所有实例都收到"；掉线靠 `afterId` 补齐 |
| 催收触发 | 定时扫 `dunning_task.next_run_at` | 扫表而非延迟队列：运营要能改期与跳过 |

**底线**：不做跨库分布式事务（XA）。一律「本地事务 + `outbox_event` 最终一致」；金额、权限、审批只在 MySQL 内闭环，非关系型可丢可重建。

## 八、落地顺序

| 阶段 | 引入 | 触发条件 |
| --- | --- | --- |
| 一期 | Redis 双实例（`cache` + `state`，见 §2.5） | 上线即需要 |
| 一期 | RabbitMQ（通知、ES 同步预留、导出、群聊推送） | 上线即需要：`outbox_event` 没有消费者就是死表 |
| 二期 | 对象存储（附件、发票 PDF） | 附件功能上线 |
| 二期 | MongoDB（IM、审计归档） | 站内 IM 上线或审计数据超 500 万行 |
| 三期 | Elasticsearch（任务、审计检索） | 单租户任务超 10 万或需要全文搜索 |

配置示例（按需启用）：

```yaml
spring:
  # 两个实例：cache 可淘汰，state 不可淘汰（maxmemory-policy 是实例级配置）
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}          # redis-cache：allkeys-lru
    redis-state:
      host: ${REDIS_STATE_HOST:localhost}
      port: ${REDIS_STATE_PORT:6380}    # redis-state：noeviction
    mongodb:
      uri: ${MONGO_URI:mongodb://localhost:27017/teamcollab_im}
  elasticsearch:
    uris: ${ES_URIS:http://localhost:9200}
  rabbitmq:
    host: ${MQ_HOST:localhost}
    port: 5672
    publisher-confirm-type: correlated   # 投递确认，outbox 置 SENT 的前提
    publisher-returns: true
    listener:
      simple:
        acknowledge-mode: manual         # 手动 ack，消费成功才确认
        prefetch: 20
        retry:
          enabled: false                 # 重试交给 §3.6 的退避队列，不用 Spring 内建重试
```

## 九、三份文档怎么分工

| 文档 | 回答什么 |
| --- | --- |
| `01-schema.sql` | 表长什么样（DDL 是唯一真相） |
| 本文 `04-nosql.md` | MySQL 之外的存储与消息怎么做、怎么保证一致 |
| `docs/index-design.md` | 每条索引为哪条查询存在、删了哪些、怎么验证 |

## 群聊与协作文档的存储分工（G 模块）

| 数据 | 主存 | 说明 |
| --- | --- | --- |
| 群聊消息 | MySQL `chat_message` | 单项目日均消息 < 5 万时够用；超过后按月归档到 MongoDB，历史消息读走归档库 |
| 消息全文检索 | ES 索引 `chat_message_idx` | 只索引 `content` + `channel_id` + `create_time`，不存附件本体 |
| 已读游标 | MySQL `chat_read_cursor` | 单行更新，热点高时可搬到 Redis `tc:chat:cursor:{channelId}:{memberId}` |
| 文件元数据 | MySQL `project_file` / `project_file_version` | 只存 `storage_key`、大小、版本；文件本体在对象存储 |
| 文档正文 | MySQL `project_doc.content_json` | 块结构与版本必须与权限、审计同库；`content_md` / `content_html` 是派生，可重建 |
| 文档检索 | ES 索引 `project_doc_idx` | 按 `project_id` 过滤后全文检索，权限在应用层二次校验 |

原则不变：**能重建的放缓存/搜索，不能重建的放 MySQL**。文件本体永远不进数据库。
