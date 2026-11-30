# TeamCollab 数据库

MySQL 8 + InnoDB + utf8mb4。共享库 + `tenant_id` 行级隔离；平台级表不带 `tenant_id`，由租户拦截器显式忽略。

> **V1.3 迁移草案（待评审）**：`migration/V1.3__business_loop.sql`（新增 20 表/字段，不删旧表）；权限种子 `init/03-seed-permissions-v1.3.sql`；模板种子 `init/04-seed-template-v1.3.sql`。
> 执行顺序：`schema/01–05` → `migration/V1.3__business_loop.sql` → `init/01` → `init/02` → `init/03` → `init/04`。详见 [docs/v1.3/04-data-model.md](../docs/v1.3/04-data-model.md)。

## 分域与执行顺序

| 顺序 | 文件 | 域 | 说明 |
| --- | --- | --- | --- |
| 1 | `schema/01-platform.sql` | 平台域 | 平台账号、平台角色/权限/菜单、套餐、订单。**不含 `tenant_id`** |
| 2 | `schema/02-tenant.sql` | 租户域 | 团队（租户）、成员、席位。必须有 `tenant_id` |
| 3 | `schema/03-project-rbac.sql` | 项目域 | 项目、项目模板、项目角色/权限/菜单、成员角色。**项目级 RBAC 的核心** |
| 4 | `schema/04-business.sql` | 业务域 | 阶段、任务、完成条件、周/日计划、评论、通知 |
| 5 | `schema/05-collaboration.sql` | 协作与客服域 | 邀请激活、延期申请、客服工单/回复、只读授权、附件元数据、任务事件 |
| 6 | `nosql-design.md` | 非关系型设计 | 实体归属判据、MongoDB/Redis/ES/对象存储设计、跨库一致性 |
| 7 | `init/01-seed-platform.sql` | 初始化 | 唯一超管、2 个平台角色（超管/客服）、平台菜单、套餐 |
| 8 | `init/02-seed-template.sql` | 初始化 | 旧 seed 6 个项目模板 + 模板角色骨架；V1.3 建议只保留 SOFTWARE/CUSTOM，其余 4 个标 DRAFT/占位 |
| 9 | `migration/V1.3__business_loop.sql` | 迁移 | V1.3：身份/订阅/模板/退款/发票/工单/审计，新增 20 表 |
| 10 | `init/03-seed-permissions-v1.3.sql` | 初始化 | 86 条权限目录 + 平台角色绑定 + 3 个项目角色模板 |
| 11 | `init/04-seed-template-v1.3.sql` | 初始化 | SOFTWARE v1 模板内容（5 阶段 10 个任务蓝图） |

> 当前 schema 为 **41 张关系表**；V1.3 迁移后为 **61 张表 + 1 个视图**（见顶部说明）。

## 权限模型（两层 + 项目级）

```
平台域（无 tenant_id）
  platform_admin ── platform_admin_role ── platform_role ── platform_role_permission ── platform_permission
                                                └──────── platform_role_menu ────────── platform_menu

租户域（tenant_id）
  tenant ── tenant_member
     │
     └── project ── project_role ── project_role_permission ── project_permission
              │          └──────── project_role_menu ───────── project_menu
              └── project_member_role（成员在项目中的角色，一人多项目多角色）

模板域（无 tenant_id，平台维护只读）
  project_template ── template_role ── template_role_permission
                          └────────── template_role_menu
```

关键约束：

- **平台角色不能授予租户成员**，**项目角色不能跨项目授予**，服务端校验 + 审计。
- 每个团队只有 1 个 `TENANT_OWNER`（团队超管），唯一索引保证。
- 平台只有 1 个 `PLATFORM_SUPER_ADMIN`，唯一索引保证。
- 项目角色编码在 `(tenant_id, project_id)` 内唯一，不同项目可以同名不同权限。
- 模板升级不覆盖已自定义项目：`project.template_version` 记录建项目时的模板版本。
- 延期/退款/项目申请均要求申请人与审批人不同，用 `CHECK` 约束兜底（应用层先校验）。
- 客服只读授权 ≤24h：Redis TTL 即时失效，MySQL `support_grant.status` 由定时任务兜底。
- 平台级表（含 `payment_notify`、`refund_order`、`refund_notify`、`project_template`、`template_role`）不参与租户隔离，见 `application.yml` 的 `ignore-tables`。

## 表关系（ER）

关系型核心链路（箭头为一对多，`──` 为多对多关联表）：

```
平台域
  platform_admin ── platform_admin_role ── platform_role
                                              │  ├─ platform_role_permission ── platform_permission
                                              │  └─ platform_role_menu ────── platform_menu
  package_plan ──< subscription_order ──< payment_notify
                          │  ├─< refund_order ──< refund_notify
                          │  └─< invoice

租户域 + 项目域（业务主线）
  tenant ──< tenant_member ──< tenant_invite
     │            │
     │            └──< project_member_role >── project_role
     │                                            ├─ project_role_permission ── project_permission
     │                                            └─ project_role_menu ────── project_menu
     └──< project ──< project_phase ──< task
            │  ↑           │              ├─< task_collaborator ── tenant_member
            │  │           │              ├─< task_condition
            │  │           │              ├─< task_delay_apply ── tenant_member（审批人）
            │  │           │              ├─< task_event
            │  │           │              └─< task_comment ──< attachment
            │  │           └─< week_plan ──< daily_plan
            │  └─ project_apply（审批通过后生成 project，申请人→负责人）
            └─< attachment

客服域（跨域引用，不走租户拦截器）
  support_ticket ──< support_ticket_reply
        │  └─< support_grant ── platform_admin（被授权客服）
        └──────── tenant（工单归属）
```

非关系型关联（逻辑引用，非数据库外键）：

```
MongoDB conversation ──< message ──(mentions)── tenant_member
       └── conversation_state ── tenant_member
       message.file.object_key ──> attachment.object_key ──> 对象存储
Redis  tc:unread / tc:online / tc:token / tc:idem / tc:grant / tc:cache
       └─ 键中带 tenant_id，按租户前缀隔离；由 MongoDB 消息事件与 MySQL 状态事件驱动更新
ES     tc_audit_*  <- tenant_audit_log      tc_task_* <- task / task_comment
       └─ 只读投影，不作为数据源，丢失可从 MySQL 重建
```

## 统一字段约定

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `bigint unsigned` | 自增主键 |
| `tenant_id` | `bigint` | 租户隔离键，平台级表无此字段 |
| `create_time` | `datetime` | 默认 `CURRENT_TIMESTAMP` |
| `update_time` | `datetime` | `ON UPDATE CURRENT_TIMESTAMP` |
| `is_deleted` | `tinyint` | 逻辑删除，MyBatis-Plus 同名配置 |
| `version` | `int` | 乐观锁，任务/计划/席位等并发表需要 |

索引命名：`pk_` 主键、`uk_` 唯一、`idx_` 普通。所有字段写 `COMMENT`。
