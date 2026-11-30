# TeamCollab 数据库

MySQL 8 + InnoDB + utf8mb4。共享库 + `tenant_id` 行级隔离；平台级表不带 `tenant_id`，由租户拦截器显式忽略。

## 分域与执行顺序

| 顺序 | 文件 | 域 | 说明 |
| --- | --- | --- | --- |
| 1 | `schema/01-platform.sql` | 平台域 | 平台账号、平台角色/权限/菜单、套餐、订单。**不含 `tenant_id`** |
| 2 | `schema/02-tenant.sql` | 租户域 | 团队（租户）、成员、席位。必须有 `tenant_id` |
| 3 | `schema/03-project-rbac.sql` | 项目域 | 项目、项目模板、项目角色/权限/菜单、成员角色。**项目级 RBAC 的核心** |
| 4 | `schema/04-business.sql` | 业务域 | 阶段、任务、完成条件、周/日计划、评论、通知 |
| 5 | `init/01-seed-platform.sql` | 初始化 | 唯一超管、6 个平台角色、平台菜单、套餐 |
| 6 | `migration/` | 迁移 | Flyway 风格 `V<版本>__描述.sql`，上线后只追加不改历史 |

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
