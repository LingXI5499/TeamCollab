# 04 · 目标数据模型与迁移说明

> 目标：在不破坏旧表的前提下，把“身份、权益、模板/角色、退款/发票/券、工单/审计”五块补齐。
> 结果：**已落地为 62 张表**，建表见 `database/01-schema.sql`、种子见 `database/03-seed.sql`、校验见 `database/02-verify.sql`。
> 本文件保留设计推演过程；**表结构与字段以 `01-schema.sql` 为准**。

## 1. 设计原则

1. **身份与成员分离**：`sys_user` 是全局账号；`tenant_member` 是“某人在某租户的成员关系”。同一人可加入多团队。
2. **权限目录唯一**：`permission` 是唯一目录；角色只引用 `perm_code`，不再为每个项目复制一份权限点。
3. **模板与角色分离**：`project_template` 只描述结构；`role_template` 只描述权限/菜单；建项目做双快照。
4. **权益快照不可变**：`tenant_subscription` append-only，退款/续费/升级都追加新快照，不原地改。
5. **钱与状态分离**：订单、支付回调、退款、发票、订阅各有状态机；开票状态不混入订单。
6. **一本账两视图**：`operation_log` 存全量操作/审计/登录；`platform_audit_log` 是只读视图，兼容旧代码。
7. **旧表不删**：`tenant_audit_log`/`platform_permission`/`project_permission`/`template_role` 保留一个版本，标“deprecated”。

## 2. 新增 20 张表

### 2.1 身份与租户（6）

| 表 | 作用 | 关键字段 | 唯一/索引 |
| --- | --- | --- | --- |
| `sys_user` | 全局账号 | email、phone、password_hash、two_factor_secret、status、last_login_at | `uk_email`、`uk_phone` |
| `tenant_apply` | 开通申请 | apply_no、team_name、owner_email、plan_code、seat_count、status、applicant_id、reviewer_id、reject_reason | `uk_apply_no`；`idx_status` |
| `login_log` | 登录日志 | user_id、tenant_id、login_type、result、ip、user_agent、fail_reason | `idx_user_time`、`idx_tenant_time` |
| `tenant_subscription` | 权益快照 | tenant_id、seq、prev_id、plan_code、plan_version、seat_limit、project_limit、feature_json、period_start/end、status、source_order_no | `uk_tenant_seq(tenant_id,seq)`；`idx_tenant_status` |
| `tenant_usage_snapshot` | 月度用量 | tenant_id、stat_month、seat_used、project_count、storage_mb、api_calls | `uk_tenant_month` |
| `platform_cost_record` | 平台成本 | cost_no、cost_type、cost_name、amount、period、allocation_rule、tenant_id、created_by | `uk_cost_no`；`idx_period` |

### 2.2 权限与模板（5）

| 表 | 作用 | 关键字段 | 唯一/索引 |
| --- | --- | --- | --- |
| `permission` | 统一权限目录 | perm_code、perm_name、scope（PLATFORM/TENANT/PROJECT）、perm_type、perm_group、status | `uk_perm_code`；`idx_scope_group` |
| `role_template` | 平台角色治理模板 | role_code、role_name、version、scope、permissions_json、menus_json、data_scope、publish_status、published_by/at | `uk_role_version(role_code,version)` |
| `tenant_role_template` | 租户角色模板库 | tenant_id、role_code、role_name、version、source_role_template_id、permissions_json、menus_json、data_scope、status | `uk_tenant_role_version`；`idx_tenant` |
| `tenant_menu` | 团队菜单目录 | parent_id、menu_code、menu_name、route_path、perm_code、sort_no、visible、default_visible | `uk_menu_code` |
| `project_member` | 项目成员实体 | tenant_id、project_id、member_id、join_status、joined_at、left_at | `uk_project_member(project_id,member_id)` |

> `role_template`/`tenant_role_template` 用 JSON 存权限与菜单编码，不再建 4 张关联表；JSON 里的每个 code 必须存在于 `permission`，由发布校验保证。

### 2.3 项目与阶段（1）

| 表 | 作用 | 关键字段 | 唯一/索引 |
| --- | --- | --- | --- |
| `phase_acceptance` | 阶段验收 | tenant_id、phase_id、applicant_id、approver_id、result、reason、applied_at、approved_at | `uk_phase_applicant(phase_id,applicant_id)`；`idx_status` |

### 2.4 计费、退款、发票、券、对账（新增 6，改造 3）

| 表 | 作用 | 关键字段 | 唯一/索引 |
| --- | --- | --- | --- |
| `order_event` | 订单事件时间线 | order_no、event_type、from_status、to_status、operator_type/id、payload | `idx_order_time` |
| `refund_event` | 退款事件时间线 | refund_no、event_type、from_status、to_status、operator_type/id、payload | `idx_refund_time` |
| `coupon` | 券定义 | code、type、discount_value、min_amount、max_discount、applies_to、quota、used、start_time、end_time、status | `uk_coupon_code` |
| `coupon_redemption` | 券核销 | coupon_id、tenant_id、order_no、status、locked_at、used_at | `uk_coupon_order(coupon_id,order_no)`；`idx_tenant_status` |
| `channel_bill` | 渠道账单 | channel、trade_no、bill_type、amount、fee、bill_time、raw_body | `uk_channel_trade_type` |
| `recon_diff` | 对账差异池 | diff_no、channel、trade_no、order_no、diff_type、amount、status、resolved_by/at | `uk_diff_no`；`idx_status` |

> 需改造的 3 张旧表：`invoice`、`refund_order`、`payment_notify`，字段见 3.1；不重复计数。

### 2.5 客服与审计（2）

| 表 | 作用 | 关键字段 | 唯一/索引 |
| --- | --- | --- | --- |
| `operation_log` | 操作/审计/登录一本账 | log_type、tenant_id、actor_type、actor_id、action、object_type、object_id、before_json、after_json、result、ip、trace_id | `idx_tenant_time`、`idx_actor_time`、`idx_action` |
| `outbox_event` | MQ 可靠投递 | aggregate_type、aggregate_id、event_type、payload、status、retry_count、next_retry_at | `idx_status_retry` |
| `platform_audit_log`（视图） | 兼容旧代码 | 从 `operation_log` 过滤平台域 | 只读视图 |

> 20 张新增的准确清单：`sys_user`、`tenant_apply`、`login_log`、`tenant_subscription`、`tenant_usage_snapshot`、`platform_cost_record`、`permission`、`role_template`、`tenant_role_template`、`tenant_menu`、`project_member`、`phase_acceptance`、`order_event`、`refund_event`、`coupon`、`coupon_redemption`、`channel_bill`、`recon_diff`、`operation_log`、`outbox_event`。`platform_audit_log` 是视图，不计入表数。

## 3. 旧表改造（不删表）

### 3.1 身份与租户

| 表 | 新增/修改 | 说明 |
| --- | --- | --- |
| `tenant` | `timezone`、`logo_url`、`company_size`、`billing_status`、`period_start`、`period_end`、`lifecycle_stage`、`activated_at`、`initialized_at`、`first_project_at`、`closed_at` | `lifecycle`/`status` 保留兼容；新代码读写新字段 |
| `tenant_member` | `user_id`、`joined_at` | `user_id` 先可空，回填后加唯一 `(tenant_id,user_id)`；`password` 逐步废弃 |
| `tenant_invite` | `user_id` 可空、`accepted_user_id` | 邀请接受时关联全局用户 |
| `package_plan` | `seat_price`、`feature_json`、`plan_version`、`trial_days`、`storage_gb`、`api_limit`、`effective_from`、`effective_to` | 套餐版本化 |
| `subscription_order` | `billing_months`、`plan_version`、`seat_unit_price`、`extra_seat_count`、`coupon_id`、`currency`、`tax_amount`、`grant_status`、`grant_retry`、`idempotency_key`、`auto_renew` | 金额可复算；授予失败可重试 |
| `payment_notify` | `amount`、`currency`、`processed`、`fail_reason`、`processed_at` | 金额核对/处理态 |
| `refund_order` | `subscription_id`、`invoice_id`、`reason_code`、`evidence`、`retry_count`、`version`、`active_slot` | 绑定快照/发票；并发退款唯一 |
| `invoice` | `invoice_no`、`red_of_invoice_id`、`tax_rate`、`tax_amount`、`pdf_key`、`applicant_id` | 发票号/红冲/税额 |

### 3.2 权限与模板

| 表 | 新增/修改 | 说明 |
| --- | --- | --- |
| `project` | `project_code`、`goal`、`description`、`start_date`、`end_date`、`role_policy_version`、`template_content_hash` | goal 必填 20–500 字；`project_code` 租户内唯一 |
| `project_phase` | `owner_member_id`、`accept_status`、`accepted_by`、`accepted_at` | 阶段负责人/验收 |
| `task` | `estimate_hours`、`actual_hours`、`blocked_reason`、`blocked_at`、`completed_at`、`labels` | 工时/阻塞/完成时间 |
| `week_plan` | `planned_hours`、`capacity_hours` | 周计划工时 |
| `daily_plan` | `planned_hours`、`actual_hours`、`status` | 日计划工时/状态；唯一 `(member_id,plan_date)` |
| `notification` | `channel`、`template_code`、`send_status`、`sent_at`、`retry_count`、`link_url` | 站内/邮件/短信/小程序 |
| `project_template` | `content_json`、`publish_status`、`plan_scope`、`content_hash`、`published_by/at`、`changelog`、`source_version`、`default_role_template_code` | 结构模板内容/发布/版本 |
| `project_role` | `source_role_template_id`、`source_role_code`、`template_version`、`is_customized` | 差异对比/升级 |
| `project_role_permission` | `perm_code`；`permission_id` 可空 | 引用全局目录；唯一 `(role_id,perm_code)` |
| `project_menu` | `menu_code`、`source_template_id`、`is_customized` | 只改 visible/sort |
| `support_ticket` | `first_response_at`、`resolve_due_at`、`sla_status`、`csat`、`related_order_no`、`escalated_to`、`closed_by` | SLA/回访/关联订单 |
| `support_grant` | `request_status`、`requested_by`、`approved_by`、`approved_at`、`reject_reason` | 申请-审批-限时 |
| `refund_order`/`invoice`/`payment_notify` | 见 3.1 | — |

### 3.3 废弃/降级（保留一个版本）

| 对象 | 处理 | 原因 |
| --- | --- | --- |
| `tenant_member.password` | 停写，登录走 `sys_user` | 身份与成员分离 |
| `platform_permission` | 保留只读；新代码写 `permission`（scope=PLATFORM） | 统一目录 |
| `project_permission` | 停止新增；迁到 `permission`（scope=PROJECT） | 不再每项目复制 |
| `template_role` | 停写；迁到 `role_template` | 角色模板独立 |
| `tenant_audit_log` | 停写一个版本后归档 | 统一 `operation_log` |
| `platform_audit_log`（表） | 改为视图 | 一本账两视图 |

## 4. 迁移与回填顺序

1. **建身份**：`sys_user`；按 `tenant_member.email` 去重回填；加 `user_id`；回填后加唯一 `(tenant_id,user_id)`。
2. **建权限目录**：`permission`；从 `platform_permission` + `project_permission` 去重迁入；`role_template`/`tenant_role_template`。
3. **建订阅快照**：`tenant_subscription`；按 `tenant.plan_code/seat_limit` 生成 seq=1 的初始快照（`status=ACTIVE/TRIAL`）。
4. **改计费表**：`package_plan`/`subscription_order`/`payment_notify`/`refund_order`/`invoice` 加字段；旧订单 `billing_months=1`、`plan_version=1`、`currency=CNY`。
5. **建账本**：`operation_log`/`outbox_event`；旧 `tenant_audit_log` 双写一个版本后停写。
6. **建项目成员/阶段验收**：`project_member` 从 `project_member_role` 去重回填；`phase_acceptance` 空表。
7. **补模板**：`project_template.content_json`；把 seed 的 SOFTWARE 补 v1/v2 两个版本；其他 5 个模板标 `DRAFT`/`plan_scope=[]`。
8. **改业务字段**：`project.goal` 从原型/演示数据回填；`task`/`daily_plan` 工时默认 0；`support_ticket` SLA 按优先级回填。
9. **最后改代码/页面**：旧字段保留一个版本；新接口只写新表。

## 5. 多租户与索引约定

- 所有租户表必须有 `tenant_id`；平台表不带 `tenant_id`；`operation_log.tenant_id` 可空（平台操作为空）。
- `permission`/`role_template`/`project_template` 是平台级，不带 `tenant_id`；`tenant_role_template` 带。
- 唯一键必须包含 `tenant_id`（租户内唯一）；跨租户唯一用全局表（`sys_user.email`）。
- 金额 `decimal(12,2)`；时间 `datetime`；JSON 用 `json`；状态 `varchar(24)`。
- 逻辑删除只用于业务对象；审计/事件/权益快照不做逻辑删除。
- 所有表 `create_time/update_time`；事件表只 `create_time`。

## 6. 待评审问题

1. `sys_user` 是否允许一个邮箱多个账号（工作邮箱/个人邮箱）？建议 V1 一邮箱一账号。
2. `tenant_member` 是否保留 `user_name/email` 快照？建议保留，用于邀请/审计展示。
3. `permission` 用一张表还是三张（platform/tenant/project）？建议一张 + scope，减少重复。
4. 角色模板 JSON 还是关联表？建议 JSON + 发布校验；如果要做权限差异查询，再加投影表。
5. `project_permission` 迁移窗口多长？建议一个版本（6 周），之后只读归档。
6. `tenant_subscription` 是否保留 `feature_json` 全量快照？建议保留，权益变化可追溯。

## 7. 配置与租户拦截器同步（必须做）

迁移新增了平台级/半平台级表，`application.yml` 的 `teamcollab.tenant.ignore-tables` 必须同步，否则租户拦截器会给平台表拼 `tenant_id`：

**加入忽略**
- `permission`（平台目录）
- `role_template`（平台角色模板）
- `project_template`（已有，保留）
- `payment_notify`、`refund_order`、`refund_notify`（已有表但当前漏配）
- `platform_cost_record`、`channel_bill`、`recon_diff`、`coupon`（平台级）
- `operation_log`、`outbox_event`（`tenant_id` 可空，跨平台/租户，建议忽略后由服务层显式过滤）

**移除/修正**
- `platform_audit_log` 现在是 `operation_log` 的只读视图，保留在忽略列表可读；不要再当表写入。
- `template_role` 若仍被旧代码读取，加入忽略；新代码改用 `role_template`。

**注意**
- `tenant_subscription`、`tenant_usage_snapshot`、`tenant_role_template`、`tenant_menu`、`project_member`、`phase_acceptance`、`order_event`、`refund_event`、`coupon_redemption`、`support_grant` 带 `tenant_id`，**不要**加入忽略；由拦截器正常隔离。
- `support_grant` 是跨域授权，但带 `tenant_id`，应按租户隔离 + 额外平台客服校验；不要为了“客服能查”而忽略租户条件。
