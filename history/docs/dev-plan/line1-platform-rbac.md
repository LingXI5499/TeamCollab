# 线 1 · 平台与权限：开发任务与验收清单

> 负责人：开发 A ｜ 后端独占模块（三层各一处）：`auth` `rbac` `platform` `dict`<br>
> 即 `controller/{模块}/`、`service/{模块}/`（含 `impl`）、`mapper/{模块}/`、`resources/mapper/{模块}/`<br>
> 前端独占目录：`frontend/src/views/auth` `frontend/src/views/platform`
> 依据：`AGENTS.md` 1.7 编码顺序、1.8 文件归属、`docs/api-design.md` §1–§3

## 0. 开工前置（阶段 0，三条线共同确认后再并行）

阶段 0 分两半，**都由线 1 负责**：0A 后端公共、0B 前端公共。其他两条线在 0A/0B 完成前，只做页面静态稿与读文档，不接后端。

### 0A 后端公共

- [ ] `common` 八个包就位：`Result`/`PageResult`、`ResultCode`、异常类、`UserContext`/`TenantContext`、`JwtUtil`、`IdGenerator`、`LongToStringSerializer`
- [ ] `config` 就位：`SecurityConfig`、`MybatisPlusConfig`（租户拦截 + 分页）、`WebMvcConfig`（CORS）、`RabbitConfig`（exchange/queue/binding）
- [ ] `interceptor` 就位：`JwtAuthenticationFilter`、`TenantHeaderInterceptor`
- [ ] `handler` 就位：`GlobalExceptionHandler`（400/401/403/404/409/429/500）
- [ ] `aspect` 就位：`@RequirePerm` + 切面、`@AuditLog`
- [ ] `job` 就位：`OutboxRelayJob`（扫 `outbox_event` 投递，500ms，`SKIP LOCKED`）
- [ ] `listener` 就位：消费基类（反序列化 + 幂等校验 + 异常不吞）
- [ ] 数据库 81 张表建好，`02-verify.sql` 75 项全 PASS

### 0B 前端公共（必须与 0A 一起做完，否则三线各写一套）

- [ ] `api/http.ts`：axios 实例、`Authorization` 注入、统一错误处理、**`401` 自动刷新**（refresh 失败才踢出）
- [ ] `api/index.ts`：按模块导出 API 函数，路径与 `api-design.md` 一致
- [ ] `router/index.ts` + `guards.ts`：路由骨架、未登录跳登录、无权限跳 403、`meta.perm` 校验
- [ ] `stores/user.ts`：当前用户、团队、token 存取（登录态唯一来源）
- [ ] `stores/permission.ts`：权限码集合 + `hasPerm()` + `rbacVersion`
- [ ] `directives/perm.ts`：`v-perm` 指令，无权限移除节点
- [ ] `layouts/DefaultLayout.vue`：侧栏 + 顶栏 + 面包屑，菜单来自 `/api/users/me/menus`
- [ ] `components/AppTable.vue`：统一分页表格（`page`/`size`/`total`/`items`）
- [ ] `components/charts/useChart.ts`：ECharts 按需引入 + `ResizeObserver` + `onUnmounted` 里 `dispose()`
- [ ] `types/api.d.ts`：统一响应、分页、错误体类型

> 0B 的验收：`npm run dev` 起得来；登录后能拿到权限码并渲染菜单；`v-perm` 在无权限时确实隐藏按钮。详见 [总览 §0B](README.md)。

## 1. 任务清单

| 编号 | 任务 | 涉及表 | 接口 | 前端页面 | 依赖 |
| --- | --- | --- | --- | --- | --- |
| T1-01 | 注册：邮箱/手机 + 验证码 | `sys_user` `verification_code` | `POST /api/users`、`POST /api/verification-codes`、`POST /api/verification-code-checks` | `RegisterPage.vue` | 阶段 0 |
| T1-02 | 登录：双 Token + 我的团队 | `sys_user` `platform_admin` `tenant_member` `user_session` | `POST /api/sessions` | `LoginPage.vue` | T1-01 |
| T1-03 | 会话跟踪：列表、单设备下线、刷新 | `user_session` | `GET /api/sessions`、`DELETE /api/sessions/{id}`、`PUT /api/sessions/current` | `SessionPanel.vue` | T1-02 |
| T1-04 | 改密码：校验原密码，作废其他会话 | `sys_user` `user_session` | `PUT /api/users/me/password` | `ChangePasswordDialog.vue` | T1-03 |
| T1-05 | 邮箱/手机绑定与认证 | `sys_user` `verification_code` | `PUT /api/users/me`（带 code） | `AccountSecurity.vue` | T1-01 |
| T1-06 | 双因子：生成密钥、校验绑定 | `sys_user` | `POST /api/users/me/totp-secret`、`PUT /api/users/me/totp-secret` | `AccountSecurity.vue` | T1-05 |
| T1-07 | 权限判定：并集 + 菜单树 + 批量校验 | 三域角色/权限/菜单关联表 | `GET /api/users/me/permissions`、`/menus`、`POST /api/users/me/permission-checks` | 全局 `permission.ts` store | T1-02 |
| T1-08 | 权限目录：查询、新增、改码、启停 | `permission` | `GET/POST /api/permissions`、`PUT /api/permissions/{id}` | `PermissionCatalog.vue` | T1-07 |
| T1-09 | 平台角色：CRUD、分配权限、分配菜单、启停 | `platform_role` `platform_role_permission` `platform_role_menu` | `/api/platform/roles*` | `PlatformRoleList.vue` | T1-08 |
| T1-10 | 平台账号：CRUD、授角色、转让超管 | `platform_admin` `platform_admin_role` | `/api/platform/admins*` | `PlatformAdminList.vue` | T1-09 |
| T1-11 | 平台菜单树：CRUD、排序、显隐 | `platform_menu` | `/api/platform/menus*` | `PlatformMenuTree.vue` | T1-09 |
| T1-12 | 超管硬规则：权限恒等于 PLATFORM 全量、唯一不可增 | `platform_role_permission` `platform_admin_role` | — | — | T1-09 |
| T1-13 | **租户注销与数据交付**：申请、审批、打包、下载、到期删除 | `tenant_offboarding` `export_task` | `/api/teams/{id}/offboarding-requests*` | `OffboardingPanel.vue` | T1-10 |

## 2. 验收清单

### 2.1 接口契约

- [ ] 路径、方法、状态码与 `docs/api-design.md` §2/§3 完全一致；成功不套壳，失败返回 `{code,message}`
- [ ] 创建返回 `201`，删除返回 `204`，校验失败返回 `400`，未登录 `401`，越权 `403`
- [ ] 所有接口在 `@Valid` 上写清 message，错误可直接展示给用户

### 2.2 权限与越权（必测）

- [ ] 用租户 A 的 Token 请求租户 B 的数据 → `403`，且不泄露资源是否存在
- [ ] 不传 `X-Tenant-Id` 访问 `/api/teams/**` → `403`
- [ ] `X-Tenant-Id` 与 Token 内租户不一致 → `403`（不允许只改请求头切团队）
- [ ] 传别人项目的 `projectId` 调 `/api/users/me/permissions` → `403`
- [ ] 项目权限不跨项目叠加：同一人在 A 项目 LEAD、B 项目 MEMBER，B 项目下无 `project:task:verify`
- [ ] 客服角色无法获得 `platform:role:manage` 等六项超管独有权限（服务端二次校验，不靠前端隐藏）

### 2.3 会话与账号

- [ ] 同一账号两设备登录，两条 `user_session` 并存，互不挤掉
- [ ] 改密码后，除当前会话外的其他会话失效
- [ ] 登出后 refresh token 立即失效，access token 到期自然失效
- [ ] 验证码 60 秒内重复发送被拒；校验失败 5 次后该码作废

### 2.4 数据与审计

- [ ] 角色/权限/菜单变更写 `operation_log`，并 `INCR tc:rbac:ver:{tenantId}`
- [ ] 前端拉到的 `rbacVersion` 与 Redis 一致，变更后重新拉取生效
- [ ] 平台账号与租户成员两套体系互不越权（平台角色不能授予租户成员）

### 2.4.1 权限查询性能

- [ ] `GET /api/users/me/permissions` 在 5000 条成员关系下 P99 < 100ms
- [ ] 三层权限查询的 SQL 全部命中索引：`tenant_member(tenant_id,user_id)`、`tenant_member_role(member_id)`、`tenant_role_permission(role_id)`
- [ ] 缓存命中时不再查库（开 MyBatis SQL 日志验证，二次请求零 SQL）
- [ ] 改角色后 1 秒内新权限生效（`tc:rbac:ver` 版本号失效验证）
- [ ] Redis 停掉后接口仍可用（回源 MySQL），只是变慢

### 2.5 租户注销

- [ ] 申请人必须是该租户 OWNER，审批人是平台账号，且两者不同（`chk_offboard_sep`）
- [ ] 状态流转 APPLIED → APPROVED → PACKING → READY → COMPLETED 或 REJECTED，跳步返回 `409`
- [ ] READY 状态必须已有 `data_package_key`，否则校验不通过
- [ ] 数据包 7 天过期，过期后文件删除但注销单保留；物理删除有 30 天窗口且写审计
- [ ] 注销期间租户只读：不能建项目、不能加成员

### 2.6 交付定义（DoD）

- [ ] Service 层单测覆盖正常与异常分支；Controller 用 `@WebMvcTest`
- [ ] `mvn -q -DskipTests compile` 与 `mvn test` 通过
- [ ] 前端 loading / empty / error / success 四态齐全
- [ ] 本清单全部勾选，`docs/api-design.md` 已同步（如有改动）
