# 线 3 · 商业与协作：开发任务与验收清单

> 负责人：开发 C ｜ 后端独占模块（三层各一处）：`billing` `support` `chat` `file` `doc` `audit` `notification`<br>
> 即 `controller/{模块}/`、`service/{模块}/`（含 `impl`）、`mapper/{模块}/`、`resources/mapper/{模块}/`
> 前端独占目录：`views/billing` `views/support` `views/chat` `views/file` `views/doc`
> 依据：`docs/api-design.md` §6.1/§6/§7/§8，`database/01-schema.sql` 模块 D/E/G（27 张表）

## 0. 开工前置

- [ ] 阶段 0A 后端公共就位（含 `RabbitConfig`、`OutboxRelayJob`）
- [ ] 阶段 0B 前端公共就位（axios / 路由守卫 / 权限指令 / 布局 / store）
- [ ] 线 1 的权限判定可用（本线大量接口按 `platform:*` 与 `project:*` 鉴权）
- [ ] 对象存储（OSS/MinIO）连通，能拿直传凭证与签名下载 URL

## 1. 任务清单

| 编号 | 任务 | 涉及表 | 接口 | 前端页面 | 依赖 |
| --- | --- | --- | --- | --- | --- |
| T3-01 | 套餐与订阅快照：版本化、权益生效 | `package_plan` `tenant_subscription` | `/api/platform/plans*` | `PlanList.vue` | T1-09 |
| T3-02 | 下单与支付回调：验签幂等、授予权益、开票 | `subscription_order` `order_event` `payment_notify` `invoice` | `/api/orders*`、`/api/payment-notifies` | `CheckoutPage.vue` | T3-01 |
| T3-03 | 退款：客服初审 + 超管终审 + 原路退回 | `refund_order` `refund_event` `refund_notify` | `/api/refunds*`、`/review`、`/approval` | `RefundBoard.vue` | T3-02 |
| T3-04 | 对账与成本：渠道账单、差异池、毛利 | `channel_bill` `recon_diff` `platform_cost_record` | `/api/reconciliation*` | `ReconcilePanel.vue` | T3-02 |
| T3-05 | 工单与客服授权：受理、回复、≤24h 只读授权 | `support_ticket` `support_ticket_reply` `support_grant` | `/api/support/tickets*`、`/grants*` | `TicketBoard.vue` | T1-09 |
| T3-06 | 群聊：频道、消息、引用、撤回、已读游标 | `chat_channel` `chat_message` `chat_read_cursor` | `/api/projects/{id}/channels*`、`/api/channels/{id}/messages*` | `ProjectChatPanel.vue` | T2-04 |
| T3-06a | **实时通道**：WS 握手鉴权、订阅校验、心跳、Redis Pub/Sub、断线补齐、降级轮询 | — | `ws://host/ws/chat` | `useChatSocket.ts` | T3-06 |
| T3-07 | 项目文件：目录树、上传、覆盖版本、签名下载 | `project_folder` `project_file` `project_file_version` | `/api/projects/{id}/folders*`、`/api/folders/{id}/files`、`/api/files/*` | `ProjectFileExplorer.vue` | T2-04 |
| T3-07a | **分片上传与秒传**：预签名凭证、init/part/complete、SHA-256 秒传 | `project_file.file_hash` | `/api/files/check-hash`、`/upload-tickets` | `FileUploader.vue` | T3-07 |
| T3-07b | **预览与安全**：Office 转 PDF 缓存、图片缩略图、ClamAV 异步扫描 | `project_file` | `/download-url`、`/preview-url` | `FilePreviewDrawer.vue` | T3-07 |
| T3-08 | 协作文档：文档树、块编辑器、发布、版本 diff | `project_doc` `project_doc_version` | `/api/projects/{id}/docs*`、`/api/docs*` | `DocSpace.vue` `BlockDocEditor.vue` | T2-04 |
| T3-08b | **协同编辑**：Yjs CRDT、WS 二进制帧、在线光标、断线补发、定时落盘 | `project_doc.content_json` | `ws://host/ws/docs/{docId}` | `useDocCollab.ts` | T3-08 |
| T3-08c | **行内评论**：块锚定、回复、解决、@ 通知 | `project_doc_comment` | `/api/docs/{id}/comments*` | `DocCommentPanel.vue` | T3-08 |
| T3-08a | **文档检索与导出**：ES 索引、按项目过滤、单篇/整库导出 | `project_doc` + ES | `/docs/search`、`/export` | `DocSearchBar.vue` | T3-08 |
| T3-09 | 通知：站内信、已读、邮件/SMS 触达 | `notification` `outbox_event` | `/api/notifications*` | `NotificationCenter.vue` | 阶段 0 |
| T3-10 | 审计：查询、筛选、导出 | `operation_log` | `/api/audit-logs*` | `AuditLogList.vue` | T1-09 |
| T3-11 | **导出中心**：项目报告 / 任务清单 / 成员负载 / 审计 / 文档打包，异步 + 签名下载 | `export_task` | `/api/exports*` | `ExportCenter.vue` | T3-02 |
| T3-12 | **催收**：到期前 T7/T3/T1、逾期 O1/O7、停服；同一订单同阶段只催一次 | `dunning_task` | `/api/platform/dunning-tasks*` | `DunningBoard.vue` | T3-02 |
| T3-13 | **通知模板与偏好**：模板 CRUD、按场景/渠道开关、退订 | `notification_template` `notification_preference` | `/api/platform/notification-templates*`、`/api/users/me/notification-preferences` | `NotificationSettings.vue` | T3-09 |
| T3-14 | **MQ 基础设施**（阶段 0 交付）：`RabbitConfig` 声明 exchange/queue/binding、`OutboxRelayJob` 扫表投递、消费幂等拦截、退避与死信 | `outbox_event` | — | — | T3-01 |
| T3-15 | **MQ 消费者**：通知、ES 同步、导出、群聊推送四个 listener，只做反序列化 + 幂等 + 调 Service | `notification` `export_task` | — | — | T3-14 |

## 2. 验收清单

### 2.1 钱的正确性（最高优先级）

- [ ] 金额一律服务端重算，前端传的金额只作参考
- [ ] 应付 = 小计 − 折扣 − 券，四条金额字段全部非负（`chk_order_amount`）
- [ ] 同一订单同时只能有一笔在途退款（`uk_order_active`），第二笔返回 `409`
- [ ] 退款初审人 ≠ 终审人（`chk_refund_three_sep`）；客服只能初审，终审走超管
- [ ] 退款申请人带 `applicant_type`，租户成员与平台账号不混用一列
- [ ] 支付/退款回调按 `(channel, trade_no)` 幂等，重复回调不重复授予权益
- [ ] 权益只看 `tenant_subscription` 最新 `ACTIVE` 快照，不看订单状态

### 2.2 发票与对账

- [ ] 一张订单只能有一张有效发票（`PENDING`/`ISSUED`），第二张返回 `409`；作废票不占位
- [ ] 已开票退款先红冲再退款，红冲票指向原票
- [ ] 渠道账单与订单差异入 `recon_diff`，处理需填说明并留处理人

### 2.3 客服与授权

- [ ] 客服默认读不到租户业务正文；排障必须租户 OWNER/ADMIN 主动授权
- [ ] 授权窗口 > 24 小时被拒（`chk_grant_24h`）；到期自动失效，撤销留痕
- [ ] 工单超 4 小时未响应升级超管；内部备注对租户不可见

### 2.4 协作内容

- [ ] 群成员 = 项目成员，不单独建群成员表；成员移出项目后不能再看新消息
- [ ] 消息只追加，撤回是 `is_deleted`，不物理删除
- [ ] 未读数实时按游标算，不做冗余计数
- [ ] 群聊上行只走 REST 落库，WS 只做下行推送；弱网重发靠 `client_msg_id` 去重，不产生重复消息
- [ ] WS 握手校验 JWT 与项目成员身份；被移出项目后连接被主动关闭
- [ ] 断线重连后用 `afterId` 补齐增量，不丢消息也不重复渲染
- [ ] 多实例部署时，A 实例收到的消息能推给 B 实例上的成员（Redis Pub/Sub 验证）
- [ ] WS 不可用时自动降级 15s 轮询，界面有"实时性降低"提示
- [ ] 单用户 10 秒 20 条上限，超限返回 `429`

### 2.5 项目文件

- [ ] 文件同目录不重名；覆盖上传生成新版本，旧版本可下载回滚
- [ ] 文件本体只在对象存储，库里只存 `storage_key`，下载走签名 URL
- [ ] 上传不经过应用服务器（前端直传预签名地址），后端只签凭证与落元数据
- [ ] 秒传：同项目同 `file_hash` 命中后 0 字节传输，直接建记录
- [ ] 分片上传：>20MB 走 init/part/complete，单片失败只重传该片
- [ ] 扩展名白名单 + MIME 魔数校验，伪装扩展名被拒；病毒扫描未通过的文件禁止下载
- [ ] Office 预览异步转 PDF，未就绪返回 `202`，前端显示"转换中"

### 2.6 协作文档

- [ ] 只有「发布」才写入历史版本，草稿保存不膨胀版本
- [ ] 块结构 `content_json` 为唯一真相，`content_md` / `content_html` 可重建（清空后能重新生成）
- [ ] 两人同时编辑同一段不冲突：CRDT 合并，刷新后内容一致，不出现「文件已被修改」
- [ ] 只读成员能实时看到内容但不能提交更新（服务端拒绝）
- [ ] 行内评论锚定到块，块被编辑后锚点仍在；解决后折叠不删除
- [ ] 全文检索先按 `project_id` 过滤，再校验项目成员，ES 不承担鉴权
- [ ] 跨项目引用同一页面被拒（页面不可跨项目移动）
- [ ] 整库导出 zip 保留目录结构，导出动作写审计

### 2.7 导出

- [ ] 导出全部异步：`POST /api/exports` 返回 202 + taskId，完成后写通知，前端轮询或收推送
- [ ] 文件 7 天过期；下载走签名 URL；导出动作写 `operation_log`
- [ ] 大导出分页生成，单次上限 10 万行，超限提示缩小范围

### 2.8 催收

- [ ] 按「订单 + 阶段」唯一（`uk_order_stage`），同一阶段不重复催
- [ ] 待执行任务必须有 `next_run_at`；发送后置 SENT，失败重试 3 次后置 SKIPPED 并记原因
- [ ] 逾期 O7 仍失败则停服（`tenant.status=SUSPENDED`），停服写审计并通知客服
- [ ] 客户完成支付后，未执行的催收任务全部置 DONE

### 2.9 通知模板与偏好

- [ ] 文案只走 `notification_template`，代码里不拼字符串；模板支持 `${var}`
- [ ] 发送前查 `notification_preference`，已退订的渠道不发送（站内信不可退订）
- [ ] 模板停用后新消息不再使用，历史消息不受影响

### 2.9.1 消息队列

- [ ] 业务代码里搜不到 `RabbitTemplate` 的注入，只有 `OutboxRelayJob` 持有（`grep` 可验证）
- [ ] 业务事务回滚时 `outbox_event` 同事务回滚，不留幻影事件
- [ ] 投递器多实例并发不重复发：`FOR UPDATE SKIP LOCKED` 生效（起两个实例投同一批，观察 MQ 只收到一份）
- [ ] publish confirm 失败时 `retry_count` 递增、`next_retry_at` 按 2^n 退避，5 次后置 `DEAD`
- [ ] 同一 `eventId` 重复投递，业务只执行一次（Redis `SETNX` + 唯一键双保险）
- [ ] 消费抛异常不吞：消息进退避队列，30s 后重投，3 轮后进 DLQ
- [ ] DLQ 里能看到消息体与异常栈，支持单条重放，无批量重放入口
- [ ] 任务状态类事件保序：连发 SUBMITTED + VERIFIED，消费端按序处理（`x-single-active-consumer` 验证）
- [ ] MQ 停掉 5 分钟再恢复：`outbox_event` 积压但不丢，恢复后自动补投，通知全部送达

### 2.9.2 索引与查询

- [ ] 本线新增的每条查询都在 `docs/index-design.md` §2 有对应索引，或说明为什么不建
- [ ] 五个核心列表接口（工单、订单、导出、催收、消息流）`EXPLAIN` 的 `type` 均不为 `ALL`
- [ ] 消息流用游标分页（`WHERE id < ?`），无 `LIMIT offset, n`
- [ ] `tenant_id` 条件命中组合索引首列或单列 `idx_tenant`，不出现"全租户扫"
- [ ] 跑一次 `02-verify.sql`，D 索引段（性能索引齐全 + 冗余检测）全 PASS

### 2.10 通知与审计

- [ ] `notification` 按 `(event_id, receiver_id)` 去重，重复消费不重复发
- [ ] `outbox_event` 与业务同事务写入，投递失败可重试
- [ ] `operation_log` 只追加，任何接口都不提供物理删改；导出需二次确认并写审计

### 2.11 交付定义（DoD）

- [ ] 金额相关单测覆盖：折扣、券、部分退、跨期退、红冲
- [ ] 对象存储异常有降级提示，不吞异常
- [ ] 前端大文件上传有进度与断点续传提示
- [ ] `mvn test` 通过，本清单全部勾选
