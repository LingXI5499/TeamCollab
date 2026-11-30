# TeamCollab 非关系型存储设计

## 一、为什么要分库：判断依据

不是「时髦就用 NoSQL」，而是按数据的**结构稳定性、事务需求、查询模式、生命周期**四件事决定放在哪：

| 判据 | 关系型 MySQL | 文档型 MongoDB | KV Redis | 搜索 ES | 对象存储 |
| --- | --- | --- | --- | --- | --- |
| 结构 | 固定字段、强 schema | 半结构化、字段常变 | key → 简单值 | 文档 + 倒排索引 | 二进制大对象 |
| 事务 | 强 ACID、多表联动 | 单文档原子 | 单 key 原子 | 无事务 | 无事务 |
| 查询 | 多表 JOIN、复杂条件 | 按聚合根整体取 | 按 key 点查 | 全文 / 模糊 / 聚合 | 按 key 取文件 |
| 生命周期 | 长期、需审计 | 长期、按会话增长 | 短时、可过期 | 长期、冷归档 | 长期 |
| 典型实体 | 订单、任务、角色、审批单 | 消息、会话、通知正文 | 在线状态、未读数、令牌、幂等键 | 日志检索、任务全文搜 | 附件二进制 |

**一句话原则**：凡是「要和其他实体一起事务提交、要 JOIN、要审计」的放 MySQL；凡是「跟着一个聚合根整体读写、结构多变」的放 MongoDB；凡是「读极多写极多、允许丢失、需要 TTL」的放 Redis。

## 二、实体归属总表（全部实体）

### 2.1 关系型（MySQL 8 / InnoDB）—— 41 张表

| 域 | 实体 | 表 | 为什么关系型 |
| --- | --- | --- | --- |
| 平台域 | 平台账号/角色/权限/菜单 | `platform_admin` `platform_role` `platform_permission` `platform_menu` | RBAC 多对多、需 JOIN 与唯一约束 |
| 平台域 | 账号角色/角色权限/角色菜单 | `platform_admin_role` `platform_role_permission` `platform_role_menu` | 典型关系表 |
| 平台域 | 套餐/订单/支付回调 | `package_plan` `subscription_order` `payment_notify` | 金额 precision、支付事务、幂等唯一键 |
| 平台域 | 退款单/退款回调/发票 | `refund_order` `refund_notify` `invoice` | 状态机 + 双人复核 + 金额拆分 |
| 租户域 | 团队/成员 | `tenant` `tenant_member` | 唯一 OWNER、席位计数、登录凭据 |
| 租户域 | 邀请激活 | `tenant_invite` | 邀请码唯一、接受时与席位同事务 |
| 项目域 | 项目/项目申请/模板/模板角色 | `project` `project_apply` `project_template` `template_role` | 审批闭环、模板版本 |
| 项目域 | 项目角色/权限/菜单及关联 | `project_role` `project_permission` `project_menu` `project_role_permission` `project_role_menu` `project_member_role` | 项目级 RBAC 核心，必须 JOIN |
| 业务域 | 阶段/任务/协作者/完成条件 | `project_phase` `task` `task_collaborator` `task_condition` | 任务唯一负责人、完成条件强约束 |
| 业务域 | 周计划/日计划 | `week_plan` `daily_plan` | 乐观锁、负载统计 |
| 业务域 | 任务事件/评论/通知 | `task_event` `task_comment` `notification` | 事件需与任务事务；通知需幂等 |
| 业务域 | 延期申请 | `task_delay_apply` | 审批闭环、职责分离、累计次数 |
| 业务域 | 审计日志 | `tenant_audit_log` | 不可篡改、长期保留 |
| 客服域 | 工单/工单回复 | `support_ticket` `support_ticket_reply` | 状态机、内部备注、流程追溯 |
| 客服域 | 只读授权 | `support_grant` | 时限 + 审计 + 跨两个域的引用 |
| 文件域 | 附件元数据 | `attachment` | 业务归属关系；二进制另存对象存储 |

### 2.2 文档型（MongoDB）—— 3 个集合

消息是「跟着会话整体取、结构多变、写多读多」的典型，关系型存会让 `message` 表爆炸且 JOIN 沉重。

**`conversation`（会话）**

```js
{
  _id: ObjectId,
  tenantId: 1,
  type: "GROUP_ALL" | "GROUP_PROJECT" | "DIRECT",  // 全员群/项目群/私聊
  name: "星舟科技全员群",
  projectId: null,              // 项目群才有
  members: [                    // 成员快照，避免每次查 MySQL
    { memberId: 12, role: "OWNER", joinedAt: ISODate }
  ],
  announcement: { text: "…", editorId: 12, updatedAt: ISODate },
  lastMessage: { text: "收到", senderId: 12, at: ISODate },
  createdAt: ISODate, updatedAt: ISODate
}
// 索引：{ tenantId:1, type:1 }、{ tenantId:1, projectId:1 }、{ members.memberId:1 }
```

**`message`（消息）**

```js
{
  _id: ObjectId,
  tenantId: 1,
  conversationId: ObjectId,
  senderId: 12,
  senderName: "林知远",          // 冗余，避免回查 MySQL
  type: "TEXT" | "FILE" | "SYSTEM" | "ANNOUNCEMENT",
  content: "设计稿已上传",       // TEXT/SYSTEM
  file: { key: "tenant/1/...", name: "v2.fig", size: 204800 }, // FILE，与 attachment 对应
  mentions: [18, 23],            // @ 的成员 ID
  replyTo: ObjectId,             // 引用回复，可空
  readBy: [12, 18],              // 已读回执，群人数有限可直接内嵌
  createdAt: ISODate
}
// 索引：{ conversationId:1, createdAt:-1 }（分页）、{ mentions:1 }（@我）
// 分片键建议：{ tenantId:1, conversationId:1 }
```

**`conversation_state`（每人在每个会话的私有状态）**

```js
{
  _id: ObjectId,
  tenantId: 1,
  conversationId: ObjectId,
  memberId: 12,
  lastReadAt: ISODate,      // 最后已读时间，未读数由此实时算
  pinned: false, muted: false,
  updatedAt: ISODate
}
// 索引：{ tenantId:1, memberId:1, updatedAt:-1 }
```

> 取舍：为什么不把未读数直接存字段？未读数属于「读多写多、可被多端并发更新」的临时状态，放 Redis 更合适（见下）。MongoDB 只存 `lastReadAt` 作为持久化基准，Redis 缓存实时计数。

### 2.3 KV（Redis）—— 7 类 key

后端已引入 `spring-boot-starter-data-redis`，无需新增依赖。key 统一前缀 `tc:{env}:` 便于隔离。

| Key 模式 | 类型 | TTL | 用途 | 失效策略 |
| --- | --- | --- | --- | --- |
| `tc:online:{tenantId}:{memberId}` | String | 30s 续期 | 在线状态 | 心跳续期，断线自然过期 |
| `tc:unread:{tenantId}:{memberId}:{convId}` | Hash | 7d | 会话未读数 | 读消息时清零，会话删除时删 |
| `tc:token:refresh:{userId}` | String | 30d | Refresh Token | 登出/轮换删除 |
| `tc:token:blacklist:{jti}` | String | = JWT 剩余有效期 | 登出黑名单 | 到期自动清 |
| `tc:idem:{biz}:{key}` | String | 24h | 幂等键（支付回调、提交完成） | 到期自动清 |
| `tc:code:invite:{code}` | String | 7d | 邀请码/验证码 | 用过即删 |
| `tc:grant:{grantId}` | Hash | ≤24h | 客服只读授权缓存 | 与 `support_grant.effective_to` 同步过期 |

另有缓存类（无强 TTL 要求，靠业务失效）：`tc:cache:perm:{tenantId}:{memberId}` 权限结果缓存、`tc:cache:projectRBAC:{projectId}` 项目 RBAC 缓存、`tc:cache:plan:{memberId}:{week}` 周计划负载。

### 2.4 搜索引擎（Elasticsearch）—— 2 个索引

**当前阶段可不引入**：先用 MySQL `LIKE` + `tenant_audit_log` 索引。当数据量到千万级或需要多字段模糊检索时再上：

| 索引 | 来源 | 用途 | 同步方式 |
| --- | --- | --- | --- |
| `tc_audit_*`（按月） | `tenant_audit_log` | 审计检索、按动作/人/时间聚合 | RabbitMQ 事件 → Logstash/消费者 |
| `tc_task_*` | `task` + `task_comment` | 任务全文搜索、跨项目检索 | 任务状态变更事件同步 |

### 2.5 对象存储（OSS / MinIO）—— 1 类对象

附件二进制存对象存储，`attachment.object_key` 存 key。命名规则：

```
tenant/{tenantId}/{bizType}/{bizId}/{uuid}.{ext}
```

图片走 CDN 缩略图；下载走服务端签名 URL，避免直连暴露 bucket。

## 三、跨库一致性怎么保证

| 场景 | 涉及 | 方案 |
| --- | --- | --- |
| 邀请接受 | MySQL `tenant_invite` + `tenant_member` | 本地事务，同库 |
| 延期通过 | MySQL `task_delay_apply` + `task` + `task_event` | 本地事务，同库 |
| 退款复核 | MySQL `refund_order` + `subscription_order` | 本地事务 + 行锁 |
| 发消息 | MongoDB `message` + Redis 未读数 | 先写 MongoDB，再发 RabbitMQ 事件更新 Redis；失败重试 |
| 任务完成 | MySQL `task` + ES 索引 + 通知 | MySQL 事务提交后发领域事件，异步同步 ES 与通知 |
| 授权过期 | Redis `tc:grant` + MySQL `support_grant` | Redis TTL 到期即失效，MySQL 状态由定时任务兜底置 EXPIRED |

**底线**：跨库不做分布式事务（XA），一律「本地事务 + 事件最终一致」；关键金额与审批只在 MySQL 内闭环。

## 四、和现有配置的关系

`application.yml` 已配置 MySQL + Redis + RabbitMQ，满足 2.3 与 2.4 的事件通道。**当前无需新增依赖**即可落地全部关系型表 + Redis 设计；MongoDB 与 ES 属于第二阶段，引入时再加：

```yaml
spring:
  data:
    mongodb:
      uri: ${MONGO_URI:mongodb://localhost:27017/teamcollab_im}
    elasticsearch:
      uris: ${ES_URIS:http://localhost:9200}
```

`teamcollab.tenant.ignore-tables` 需追加平台级新表：`payment_notify`、`refund_order`、`refund_notify`、`project_template`、`template_role`、`support_grant`（客服跨域表由专门服务处理，不走租户拦截器）。
