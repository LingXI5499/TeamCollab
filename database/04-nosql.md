# TeamCollab 非关系型存储设计

> 关系型是唯一真相源（81 张表，见 `01-schema.sql`）。本文件只说明**哪些数据不该放 MySQL、放哪里、怎么保证一致**。
> 原则：钱、权限、审批、审计只在 MySQL 内闭环；非关系型只承担「临时态、消息、检索、大对象」。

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

## 三、MongoDB（第二阶段：IM 与审计归档）

关系型存消息会让 `message` 表爆炸且 JOIN 沉重；消息天然是「按会话整体读、结构多变」。

### 3.1 `conversation`（会话）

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

### 3.2 `message`（消息）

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

### 3.3 `conversation_state`（会话私有态）

```js
{ _id, tenantId, conversationId, memberId, lastReadAt, pinned, muted, updatedAt }
// 索引：{tenantId:1, memberId:1, updatedAt:-1}
```

### 3.4 `operation_log_archive`（审计冷归档）

MySQL `operation_log` 只保留套餐 `audit_days`（7/90/180/365 天），到期数据按月归档到 MongoDB，供超管按租户/动作/时间检索；归档后 MySQL 侧仅留摘要行，**归档集合只读、不提供删除接口**。

```js
{ _id, tenantId, actorType, actorId, action, objectType, objectId,
  before: {}, after: {}, result, ip, traceId, createdAt, archivedAt }
// 索引：{tenantId:1,createdAt:-1} / {action:1,createdAt:-1} / {traceId:1}
```

## 四、Elasticsearch（第三阶段：检索）

数据量到千万级或多字段模糊检索时再引入，先用 MySQL 索引 + `LIKE` 兜住。

| 索引 | 来源 | 用途 | 同步 |
| --- | --- | --- | --- |
| `tc_task_v1` | `task` + `task_comment` | 任务全文搜索、跨项目检索、按标签/负责人聚合 | 任务变更事件 → MQ → 消费者写 ES |
| `tc_oplog_v1` | `operation_log` | 审计检索、按动作/人/时间聚合、异常发现 | 审计事件异步投递，允许分钟级延迟 |

索引按 `tenant_id` 做 routing，检索时必须带租户过滤，禁止跨租户查询。

## 五、对象存储（OSS / MinIO）

附件二进制不进库，`attachment.object_key` 存路径：

```
tenant/{tenantId}/{bizType}/{bizId}/{uuid}.{ext}
tenant/{tenantId}/invoice/{invoiceNo}.pdf
```

- 上传：服务端签发直传凭证，限制 MIME 与大小（按套餐 `storage_gb` 配额）
- 下载：服务端签名 URL，有效期 5 分钟，禁止 bucket 公开
- 图片：走 CDN + 缩略图参数；删除只做逻辑删除，物理清理由生命周期规则执行

## 六、跨库一致性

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

**底线**：不做跨库分布式事务（XA）。一律「本地事务 + `outbox_event` 最终一致」；金额、权限、审批只在 MySQL 内闭环，非关系型可丢可重建。

## 七、落地顺序

| 阶段 | 引入 | 触发条件 |
| --- | --- | --- |
| 一期 | Redis（认证、幂等、锁、RBAC 缓存） | 上线即需要 |
| 二期 | 对象存储（附件、发票 PDF） | 附件功能上线 |
| 二期 | MongoDB（IM、审计归档） | 站内 IM 上线或审计数据超 500 万行 |
| 三期 | Elasticsearch（任务、审计检索） | 单租户任务超 10 万或需要全文搜索 |

配置示例（按需启用）：

```yaml
spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      database: 0
    mongodb:
      uri: ${MONGO_URI:mongodb://localhost:27017/teamcollab_im}
  elasticsearch:
    uris: ${ES_URIS:http://localhost:9200}
```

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
