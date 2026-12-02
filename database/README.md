# 数据库

MySQL 8.0.16+ / InnoDB / utf8mb4。核心文件三个，按顺序执行。

| 文件 | 作用 | 说明 |
| --- | --- | --- |
| `01-schema.sql` | 初始化建库建表 | 建库 `teamcollab` + 81 张表，分 7 模块；可重复执行（先 DROP 同名表） |
| `02-verify.sql` | 校验表与种子 | 逐项输出 PASS/FAIL；含表/列/索引/约束/RBAC/租户隔离/种子/计划与依赖 |
| `03-seed.sql` | 种子数据 | 平台 2 角色、7 个平台菜单；租户 2 角色（组长/成员）、项目 2 角色、10 个团队菜单；无项目模板 |
| `04-nosql.md` | 非关系型设计 | Redis 键空间、MongoDB 集合、ES 索引、对象存储、跨库一致性 |

## 全新库执行

```bash
mysql -u root -p < database/01-schema.sql
mysql -u root -p < database/03-seed.sql
mysql -u root -p teamcollab < database/02-verify.sql
```

`02-verify.sql` 最后一行输出 `ALL PASS · 建表与种子数据全部合规` 即为正确。它会临时创建 `_check`、`_exp_*` 校验表，执行完自动删除。

## 已有库升级

已有库按文件名顺序执行 `database/migration/` 下尚未执行的迁移。本轮精简对应的迁移是 `20261202-simplify-core.sql`：删除项目模板与自定义角色数据，把团队身份收敛为 OWNER/MEMBER，把项目角色收敛为 LEAD/MEMBER，并清理多余菜单。

订单系统入口由 `20261203-add-order-menu.sql` 补齐：平台新增「订单管理」，团队新增「订单」且只授权组长；退款、发票、对账、催收页面不恢复。

RBAC 管理入口由 `20261204-restore-rbac-menu.sql` 恢复：平台新增「角色管理 / 权限管理 / 菜单管理」，团队新增「角色权限」且只授权组长；超管拥有全部菜单，客服仅有 RBAC 只读入口。全新库的 `03-seed.sql` 已同步为平台 7 菜单、团队 10 菜单。

`database/migration/` 是增量脚本目录，只对已有库执行；全新库用 `01-schema.sql + 03-seed.sql` 即可，不需要再跑历史迁移。

## 七个模块（81 张表）

| 模块 | 表数 | 核心表 |
| --- | --- | --- |
| A 身份与账号 | 10 | `sys_user` `platform_admin` `tenant` `tenant_member` `tenant_invite` `tenant_apply` `login_log` `user_session` `verification_code` |
| B 权限与 RBAC | 13 | `permission` `platform_role` `platform_menu` `tenant_role` `tenant_menu` + 关联表 |
| C 项目与执行 | 23 | 项目 `project`+`project_member`+`project_role`+`project_menu`；阶段 `project_phase`+`phase_acceptance`；任务 `task`+`task_condition`+`task_collaborator`+`task_comment`+`task_event`+`task_delay_apply`+`task_dependency`；周计划 `week_plan`+`plan_item`；日计划 `daily_plan`+`plan_item` |
| D 商业化 | 16 | `package_plan` `tenant_subscription` `subscription_order` `payment_notify` `refund_order` `invoice` `coupon` `recon_diff` |
| E 客服与协作 | 4 | `support_ticket` `support_ticket_reply` `support_grant` `attachment` |
| F 治理与基础设施 | 6 | `operation_log` `outbox_event` `notification` |
| G 协作与内容 | 9 | `chat_channel` `chat_message` `chat_read_cursor` `project_folder` `project_file` `project_file_version` `project_doc` `project_doc_version` `project_doc_comment` |

## RBAC 收敛口径

| 域 | 角色 | 说明 |
| --- | --- | --- |
| 平台 | `PLATFORM_SUPER_ADMIN` / `PLATFORM_SUPPORT` | 超级管理员 + 客服，不再扩展其他平台角色 |
| 租户 | `TENANT_OWNER` / `TENANT_MEMBER` | 组长 + 队员；`ADMIN`、`VIEWER` 已删除 |
| 项目 | `PROJECT_LEAD` / `PROJECT_MEMBER` | 项目内只区分负责人和成员；`PROJECT_VIEWER` 已删除 |

项目创建不再选择模板：后端固定生成「需求与原型 / 开发实现 / 测试验收 / 上线与复盘」四个阶段，并创建负责人、成员两个项目角色。

这些规则不靠应用层「记得校验」，写错数据直接报错：

| 规则 | 实现 |
| --- | --- |
| 全平台只有一个超管 | `platform_admin_role.super_slot` 生成列 + 唯一索引 |
| 每个租户只有一个 OWNER | `tenant_member.owner_slot` 生成列 + 唯一索引 |
| 退款初审 ≠ 终审 | `chk_refund_three_sep`（两者都是平台账号，同表可比） |
| 同一订单只有一笔在途退款 | `refund_order.active_slot` 生成列 + `uk_order_active` |
| 不能验收自己提交的任务 | `chk_task_no_self_verify`（`verifier_id <> assignee_id`） |
| 延期新截止必须晚于原截止 | `chk_delay_forward` |
| 延期单次 ≤7 天 | `chk_delay_days` |
| 项目申请人 ≠ 审批人 | `chk_project_apply_sep` |
| 支付/退款回调幂等 | `uk_channel_trade` / `uk_channel_refund_trade` |

> 申请人与审批人分属租户成员与平台账号两套体系，天然不同人，数据库不做跨表 ID 比较。

## 常用检查

```sql
-- 某人的有效权限（租户域）
SELECT p.perm_code, p.perm_name
FROM tenant_member_role mr
JOIN tenant_role_permission rp ON rp.role_id = mr.role_id
JOIN permission p ON p.perm_code = rp.perm_code
WHERE mr.member_id = ?;

-- 某人在某项目的权限（不跨项目叠加）
SELECT rp.perm_code
FROM project_member_role mr
JOIN project_role_permission rp ON rp.role_id = mr.role_id
WHERE mr.project_id = ? AND mr.member_id = ?;

-- 当前生效订阅
SELECT * FROM tenant_subscription
WHERE tenant_id = ? AND status = 'ACTIVE' ORDER BY seq DESC LIMIT 1;
```

## 注意

- 种子里的密码是占位 BCrypt，部署前必须替换；演示口令统一 `TeamCollab@2026`。
- 旧的分片脚本（`schema/`、`init/`、`migration/`）已合并为本目录四个文件，git 历史可查；历史文档中的旧路径不再维护。
- 表间不建物理外键，一致性由应用层保证，`02-verify.sql` 提供孤儿数据检查。
- 除平台域外，业务表都带 `tenant_id` 且以它开头建索引；租户拦截器按此强制注入。
