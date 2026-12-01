# 线 3 · 商业与协作：开发任务与验收清单

> 负责人：开发 C ｜ 后端独占包：`billing` `support` `chat` `file` `wiki` `notification` `audit`
> 前端独占目录：`views/billing` `views/support` `views/chat` `views/file` `views/wiki`
> 依据：`docs/api-design.md` §6.1/§6/§7/§8，`database/01-schema.sql` 模块 D/E/G（27 张表）

## 0. 开工前置

- [ ] 阶段 0 公共类就位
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
| T3-07 | 项目文件：目录树、上传、覆盖版本、签名下载 | `project_folder` `project_file` `project_file_version` | `/api/projects/{id}/folders*`、`/api/folders/{id}/files`、`/api/files/*` | `ProjectFileExplorer.vue` | T2-04 |
| T3-08 | 知识库：页面树、Markdown 编辑、发布、版本对比 | `wiki_page` `wiki_page_version` | `/api/projects/{id}/wiki/pages*`、`/api/wiki/pages*` | `WikiSpace.vue` `WikiEditor.vue` | T2-04 |
| T3-09 | 通知：站内信、已读、邮件/SMS 触达 | `notification` `outbox_event` | `/api/notifications*` | `NotificationCenter.vue` | 阶段 0 |
| T3-10 | 审计：查询、筛选、导出 | `operation_log` | `/api/audit-logs*` | `AuditLogList.vue` | T1-09 |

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
- [ ] 文件同目录不重名；覆盖上传生成新版本，旧版本可下载回滚
- [ ] 文件本体只在对象存储，库里只存 `storage_key`，下载走签名 URL
- [ ] 知识库只有「发布」才写入历史版本，草稿保存不膨胀版本

### 2.5 通知与审计

- [ ] `notification` 按 `(event_id, receiver_id)` 去重，重复消费不重复发
- [ ] `outbox_event` 与业务同事务写入，投递失败可重试
- [ ] `operation_log` 只追加，任何接口都不提供物理删改；导出需二次确认并写审计

### 2.6 交付定义（DoD）

- [ ] 金额相关单测覆盖：折扣、券、部分退、跨期退、红冲
- [ ] 对象存储异常有降级提示，不吞异常
- [ ] 前端大文件上传有进度与断点续传提示
- [ ] `mvn test` 通过，本清单全部勾选
