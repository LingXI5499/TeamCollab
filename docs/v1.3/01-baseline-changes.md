# 01 · V1.3 基线变更清单

> 基线关系：V1.2 仍是当前开发基线；本文件是 **V1.3 变更提案**，评审通过后由文档负责人合并进 `docs/TeamCollab-开发规划-V1.3.html`。
> 变更原则：先口径、后表、再接口、最后页面；不删除旧表，不做破坏性迁移。

## 1. 版本定位

| 项 | V1.2（现状） | V1.3（提案） |
| --- | --- | --- |
| 目标 | 多租户团队协作 Demo，范围偏大 | 可演示、可收费的最小闭环；先软件项目，其他行业后置 |
| 角色 | 平台 2、团队 2/3/4/5 混用 | 平台 2（6 类岗位只留权限码）；团队 3（OWNER/ADMIN/MEMBER） |
| 权限 | 13/18/27/34/40 五套数字 | 唯一 `permission` 目录（平台/团队/项目三 scope） |
| 模板 | 6 个名义模板，无内容 | 项目结构模板 + 角色治理模板分离；V1 只做 2 个结构模板 |
| 计费 | 页面 9 态、库里 7 态，无订阅快照 | 订阅快照 + 订单/退款/发票/券状态机；沙箱支付 |
| 工单 | 有表，无 SLA/审批 | 工单 SLA + 授权审批 + 我的工单 |
| 审计 | `tenant_audit_log` 单表 | 一本账两视图（操作/审计/登录） |
| 文档 | 多套 Markdown/HTML 并存 | 唯一 V1.3 HTML + 本包 9 个附件 |

## 2. 6 个决策（签字后才开工）

| # | 决策 | 结论 | 影响 |
| --- | --- | --- | --- |
| D1 | 租户业务正文是否对平台完全隔离 | **是** | 平台接口只返回元数据；客服看正文需 `support_grant`；超管也不例外 |
| D2 | 超管是否保留全部能力但不日常介入 | **是** | 平台权限 36 条全给超管；客服 15 条左右；不建第二个超管 |
| D3 | 平台侧是否两角色最小配置 | **V1 是** | 运营/财务/审计/运维只留权限码，不建空角色；规模触发再拆 |
| D4 | 退款是否客服初审 + 超管终审 | **是** | `refund_order` 增加 `reviewer_id <> approver_id` 约束；金额服务端重算 |
| D5 | 一期是否只做核心业务 + 开通支付 | **是，且再砍** | 软件模板 1 + 空白 1；群聊/行业模板/自动续费/税控/对账延后 |
| D6 | 套餐是否沿用 4 档 | **是** | 4 档 + `seat_price/feature_json/plan_version`；V1 不做券叠加/多币种/合同价 |

## 3. 口径冲突清零表

| # | 冲突 | V1.3 唯一口径 | 要改的地方 |
| --- | --- | --- | --- |
| 1 | 表数量 30/41/46 | **现状 41；V1.3 目标 61（41 + 20 新增，不含视图）** | V1.2 第 08 章、modules.html、README 状态表 |
| 2 | 团队身份 2/3/4/5 | **3：OWNER/ADMIN/MEMBER；治理身份只算 2** | AGENTS 1.0、V1.2 默认角色矩阵、admin/team-admin/pc/members/help |
| 3 | 平台角色 2/6 | **V1 2 个；6 类改为“岗位权限组”** | AGENTS 四节、FN-06、README、database/README |
| 4 | 平台权限 13/18/34 | **以 `02-permission-catalog.csv` 为准：平台 36 条** | seed、admin 角色页、roles.html、V1.2 |
| 5 | 租户权限 18/27/40 | **团队 22 条 + 项目 28 条（同目录）** | admin/team-admin/pc 角色页、modules |
| 6 | 订单状态 7/9 | **订单 7 态；发票独立 4 态** | admin 订单页、V1.2 C02、README |
| 7 | 页面 51/54 | **实际 54 个交互页 + 客服 7 页** | README、V1.2 页面地图 |
| 8 | 模板 6 个 vs V1 只做软件 | **V1 2 个（软件+空白）；V1.5 3 个；V2 6 个** | seed、modules、README、team-admin 项目模板 |
| 9 | 模板是否绑权限 | **结构模板不绑；角色模板单独绑** | V1.2 项目模板章、C03、README |
| 10 | API 前缀 `/api` vs `/api/v1` | **统一 `/api`；版本放 `Accept` 或后续 `/api/v2`** | api-design、V1.2、闭环 V1.0、PC 文案 |
| 11 | 任务确认 `/confirm` vs `/verify` | **`/verify`**；`/confirm` 保留 1 个版本兼容 | api-design、V1.2、原型 |
| 12 | 项目申请 `POST /projects` vs `/projects/apply` | **直建 `POST /projects`；申请 `POST /projects/apply`** | V1.2 F04、api-design |

## 4. 按领域的增/删/改

### 4.1 身份与租户

**新增**
- `sys_user`：全局账号（email/phone/password/2FA/status）。
- `tenant_apply`：开通申请（自助/客服代建/审批）。
- `login_log`：登录/失败/2FA/锁定。

**修改**
- `tenant_member` 增加 `user_id`、`joined_at`；唯一键从 `(tenant_id,email)` 改为 `(tenant_id,user_id)`，email 唯一在 `sys_user`。
- `tenant` 增加 `timezone/logo_url/company_size/billing_status/period_start/period_end/lifecycle_stage/activated_at/initialized_at/first_project_at/closed_at`；`lifecycle` 保留兼容。
- 租户生命周期与计费状态拆开：`lifecycle_stage`（APPLIED→PROVISIONED→ACTIVATED→INITIALIZED→ACTIVE→CLOSED）与 `billing_status`（TRIAL→ACTIVE→PAST_DUE→SUSPENDED→CANCELLED）。

**废弃/迁移**
- `tenant_member.password` 逐步废弃；登录统一走 `sys_user`。
- `tenant_member.email` 保留为“邀请邮箱快照”，唯一性移到 `sys_user.email`。

### 4.2 角色、权限、菜单

**新增**
- `permission`：统一权限目录（`scope=PLATFORM/TENANT/PROJECT`）。
- `role_template`：平台角色治理模板（版本化，JSON 存 permissions/menus）。
- `tenant_role_template`：租户角色模板库（跨项目复用，受套餐配额）。
- `tenant_menu`：团队菜单目录（解决“团队菜单 8 项 vs 15 页”）。
- `project_member`：项目成员实体（加入/退出/无角色）。

**修改**
- `project_role` 增加 `source_role_template_id/source_role_code/template_version/is_customized`。
- `project_role_permission` 增加 `perm_code`，`permission_id` 改为可空；唯一键 `(role_id, perm_code)`。
- `project_menu` 增加 `menu_code/source_template_id/is_customized`；只允许改 visible/sort。
- `project_template` 增加 `content_json/publish_status/plan_scope/content_hash/published_by/published_at/changelog/source_version/default_role_template_code`。
- `template_role` 标记废弃，迁移到 `role_template`。

**删除/停用**
- 团队级 `VIEWER`、`TENANT_PROJECT_LEAD`：从团队角色/邀请下拉/成员筛选中移除；观察员/项目负责人只做项目角色。
- `project_permission` 作为“目录副本”停止新增；保留只读兼容，逐步迁到 `permission`。
- `platform_permission` 保留兼容；新代码查 `permission`（scope=PLATFORM）。

### 4.3 项目、阶段、任务、计划

**修改**
- `project` 增加 `project_code`（租户内唯一）、`goal`、`description`、`start_date`、`end_date`、`role_policy_version`、`template_content_hash`。
- `project_phase` 增加 `owner_member_id`、`accept_status`、`accepted_by`、`accepted_at`。
- `task` 增加 `estimate_hours`、`actual_hours`、`blocked_reason`、`blocked_at`、`completed_at`、`labels`；状态补 `BLOCKED`。
- `week_plan` 增加 `planned_hours`、`capacity_hours`；`daily_plan` 增加 `planned_hours`、`actual_hours`、`status`。
- `daily_plan` 唯一键 `(member_id, plan_date)`；`week_plan` 唯一键 `(member_id, week_start, project_id)`。

**新增**
- `phase_acceptance`：阶段验收（phase_id/applicant/approver/result/reason）。

### 4.4 计费、订单、退款、发票、券

**新增**
- `tenant_subscription`：权益快照（append-only，`tenant_id + seq` 唯一）。
- `tenant_usage_snapshot`：月度用量。
- `order_event`、`refund_event`：时间线。
- `coupon`、`coupon_redemption`：券定义/核销。
- `channel_bill`、`recon_diff`：渠道账单/差异池。
- `platform_cost_record`：成本录入。

**修改**
- `package_plan` 增加 `seat_price/feature_json/plan_version/trial_days/storage_gb/api_limit/effective_from/effective_to`。
- `subscription_order` 增加 `billing_months/plan_version/seat_unit_price/extra_seat_count/coupon_id/currency/tax_amount/grant_status/grant_retry/idempotency_key/auto_renew`。
- `payment_notify` 增加 `amount/currency/processed/fail_reason/processed_at`。
- `refund_order` 增加 `subscription_id/invoice_id/reason_code/evidence/retry_count/version/active_slot`；CHECK `reviewer<>approver`。
- `invoice` 增加 `invoice_no/red_of_invoice_id/tax_rate/tax_amount/pdf_key/applicant_id`；状态补 `RED`。

### 4.5 工单、授权、审计、消息

**修改**
- `support_ticket` 增加 `first_response_at/resolve_due_at/sla_status/csat/related_order_no/escalated_to/closed_by`。
- `support_grant` 增加 `request_status/requested_by/approved_by/approved_at/reject_reason`；状态 REQUESTED/APPROVED/ACTIVE/EXPIRED/REVOKED/REJECTED。
- `notification` 增加 `channel/template_code/send_status/sent_at/retry_count/link_url`。

**新增**
- `operation_log`：操作/审计/登录一本账。
- `outbox_event`：MQ 可靠投递。
- `platform_audit_log` 改为 `operation_log` 的只读视图（兼容旧代码）。

### 4.6 接口与文档

**新增/补齐**
- OpenAPI 3.1：认证、团队、项目、任务、计划、模板、RBAC、计费、退款、发票、券、工单、授权、通知、报表。
- 统一错误码：401/403/404/409/422/429/500，业务码沿用 40300/40901…，补计费码（40910 订单状态、40911 金额不符、40912 退款资格、40913 券不可用）。
- 幂等：写接口 `X-Idempotency-Key`；支付/退款回调按 `(channel, trade_no)` 唯一键。
- 审计：所有写操作 `@AuditLog`，失败也记；导出带水印。

### 4.7 原型

页面级修改见 `07-prototype-changes.md`。优先顺序：
1. 团队后台补“新建项目/团队初始化”；PC 移除平台控制台/角色/账单/审计（成员视角）。
2. 租户端补“退款申请/发票申请/我的工单/授权审批”。
3. 平台后台补“模板管理/经营分析/操作日志”；订单状态改 7 态；退款/发票详情补红冲。
4. 所有页面改角色口径/权限数字/菜单数量；去掉 13/18/27/34/40 手写数字。

## 5. 范围裁剪（V1 明确不做）

| 不做 | 原因 | 何时做 |
| --- | --- | --- |
| 工程/法律/经济/期末设计模板 | 无真实客户验证；6 周做不完 | V1.5/V2 |
| 自研 IM（Mongo/WS/未读） | 3 人月级；非差异化 | 接腾讯云 IM 或 V2 |
| 自动续费/委托代扣 | 需商户资质/沙箱限制 | 商业化阶段 |
| 真实税控/电子发票 | 合规门槛高 | 接合规供应商 |
| 三方对账/银企直连 | 无真实渠道流水 | 商业化阶段 |
| 多币种/多税区 | 一期只做人民币含税价 | V2 |
| 券叠加/分销/合同价 | 规则复杂，易套利 | V2 |
| SSO/SCIM/API 开放平台 | Enterprise 需求，Demo 无客户 | V2 |

## 6. 迁移与兼容顺序

1. 建 `sys_user`，回填 `tenant_member`（按 email 去重），加 `user_id`。
2. 建 `permission`，把 `platform_permission` + `project_permission` 去重迁入；建 `role_template`/`tenant_role_template`。
3. 建 `tenant_subscription`，用 `tenant.plan_code/seat_limit` 生成初始快照（status=ACTIVE/TRIAL）。
4. 建订单/退款/发票/券新表；旧表加字段；回填 `billing_months=1` 等默认值。
5. 建 `operation_log`/`outbox_event`；旧 `tenant_audit_log` 双写一个版本后停写。
6. 建 `project_member`，从 `project_member_role` 去重回填。
7. 建 `project_template.content_json`；把 seed 的 SOFTWARE 补成 v1/v2 两个版本。
8. 最后改页面与接口；旧字段保留一个版本。

## 7. 评审检查表

- [ ] 6 个决策已签字。
- [ ] 团队身份只有 3 个；观察员/项目负责人不再出现在团队角色下拉。
- [ ] 平台 36 条权限能覆盖 `07` 的平台页面按钮；客服默认权限不超过 15 条。
- [ ] 项目模板/角色模板 JSON 能通过 Schema；`06` 示例能创建项目。
- [ ] 订单/退款/发票/订阅状态机与 `03` 一致；9 态订单/发票混入已删除。
- [ ] 租户端有退款/发票/工单/授权入口；平台端有模板/财务/操作日志入口。
- [ ] 迁移在空库和旧库各跑通；旧数据不丢。
- [ ] `09` 的 25 条用例至少 20 条可自动化。
