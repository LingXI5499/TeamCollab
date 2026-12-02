# TeamCollab 接口设计 V1.3

> 契约先行：先定 OpenAPI，再写页面；前端用 mock 并行。接口变更必须同步本文件与 `01-schema.sql` 的权限码。
> 命名统一：`/api` 前缀（不混用 `/api/v1`），资源名复数，动作用子路径 `/{id}/动作`。
> **权限码唯一来源**：`permission` 表（PLATFORM 34 / TENANT 27 / PROJECT 18，共 79 条）。本文出现的权限码必须能在该表查到。

## 0. 三个概念先分清（接口为什么要这样分）

| 概念 | 本质 | 谁发起 | 谁处理 | 是否改变业务数据 | 对应实体 |
| --- | --- | --- | --- | --- | --- |
| **工单** Support Ticket | 服务求助 | 租户成员 / 客服代建 | 平台客服 | 否，只记服务过程 | `support_ticket` `support_ticket_reply` |
| **审批单** Approval | 业务决策授权 | 成员 / 负责人 / 客户 | 组长 / 管理员 / 超管 | 是，批准后服务端执行 | `project_apply` `task_delay_apply` `refund_order` |
| **核心业务** Core | 团队协作交付 | 全体成员 | 角色分工 | 是，日常 CRUD | `project` `phase` `task` `plan` |

关键区别：**审批单是「等别人点头才生效」的业务动作**，接口必须做成「申请 → 审批 → 执行」三段，服务端保证申请人与审批人分离；**工单只是求助记录**，处理过程不写回业务表（需要看业务正文时走只读授权）。

## 1. 通用约定

### 请求头

| Header | 必填 | 说明 |
| --- | --- | --- |
| `Authorization: Bearer {token}` | 是 | JWT access token，2 小时有效 |
| `X-Tenant-Id` | 租户域/项目域必填 | 租户 ID；平台域接口不传 |
| `X-Idempotency-Key` | 写接口建议 | 幂等键，Redis `tc:idem` 24h |
| `X-Trace-Id` | 否 | 链路追踪，缺省服务端生成 |

### RESTful 约定

| 规则 | 说明 |
| --- | --- |
| 资源用复数名词 | `/api/tasks`、`/api/projects/{id}/roles`，路径里不出现 `get/create/update/delete` |
| 动作用 HTTP 方法表达 | GET 查、POST 建、PUT 全量改、PATCH 局部改、DELETE 删 |
| 动作落成子资源 | 提交任务 = `POST /api/tasks/{id}/submission`；验收 = `POST /api/tasks/{id}/verification`；不写 `/submit`、`/verify` 这类动词 |
| 状态码承载语义 | 200 查/改成功、201 已创建、204 已删除、400 参数错、401 未登录、403 无权限、404 不存在、409 状态冲突、500 服务端错 |
| 查询条件走 Query | `GET /api/tasks?projectId=3&status=DOING&page=1&size=20` |
| 分页统一 | 请求 `page`（从 1 开始）/`size`（上限 100）；响应 `{ "page":1, "size":20, "total":135, "items":[] }` |

### 响应体

- **成功**：不套壳，body 直接是资源或分页对象；`201` 返回创建后的资源，`204` 无 body。
- **失败**：HTTP 状态码 + 统一错误体，前端按 `code` 分支，`message` 可直接展示。

```json
{ "code": 409, "message": "该订单已有一笔进行中的退款" }
```

**安全约定**：403 同时覆盖「无权限」与「资源不属于你」，不区分二者，避免探测资源是否存在。

> 本文部分早期示例仍写成 `{ "code":0, "data":{...} }` 的旧壳，是为兼容已对接的前端联调分支；**新接口一律按上面「不套壳」实现**，两套不混用。

### 三层校验（每个写接口都要过）

1. **菜单**：控导航可见，不作为授权依据
2. **权限码**：`@RequirePerm("project:task:verify")` 控接口
3. **数据范围**：项目负责人 / 任务负责人二次校验，前端隐藏按钮不算数

任一层失败写 `operation_log`（`result=DENIED`）。

### 权限码口径

权限码三段式 `域:资源:动作` 或 `域:资源:子动作`：

| 域 | 前缀 | 数量 | 举例 |
| --- | --- | --- | --- |
| 平台 | `platform:` | 34 | `platform:tenant:create` `platform:order:refund:approve` |
| 租户 | `team:` | 27 | `team:member:invite` `team:project:apply` |
| 项目 | `project:` | 18 | `project:task:verify` `project:phase:accept` |

**权限不叠加**：项目权限只在当前项目内生效，同一个人在不同项目可以是不同角色，互不继承。

### 错误码

只用 7 个常见码，与 HTTP 状态码一致；细分原因写在 `message` 里。

| 码 | 含义 | 典型场景 |
| --- | --- | --- |
| 400 | 参数校验失败 | 完成条件为空、延期原因未填 |
| 401 | 未登录 / 登录已失效 | Token 过期、未带 Authorization |
| 403 | 无权限，或资源不属于当前租户 | 越权访问、未带 `X-Tenant-Id`、跨租户访问 |
| 404 | 资源不存在 | 项目 ID 不存在 |
| 409 | 与当前状态冲突 | 席位已满、条件未满足、日计划已锁定、审批人=申请人、延期超次数、乐观锁冲突、角色被引用、权限码 scope 不匹配 |
| 429 | 请求过于频繁 | 群聊刷屏、验证码连发、接口限流 |
| 500 | 服务端错误 | 未捕获异常 |

> 409 的具体原因由 `message` 区分，前端不需要为每种冲突写一套分支。

---

## 2. 认证与账号：会话与「我」

登录是创建会话，登出是删除会话，刷新是替换会话凭证；「我」是当前主体下的资源集合。

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/users` | — | 注册账号，`201`；邮箱/手机号需先过验证码 |
| POST | `/api/sessions` | — | 登录，创建会话，`201` 返回双 Token + 我的团队 |
| DELETE | `/api/sessions/current` | — | 登出，销毁 refresh token，返回 `204` |
| PUT | `/api/sessions/current` | — | 用 refresh token 换新的 access token |
| GET | `/api/users/me` | — | 当前用户 + 团队角色 + 项目角色列表 |
| GET | `/api/users/me/teams` | — | 我加入的团队 |
| GET | `/api/sessions` | — | 我的登录会话列表（设备 / IP / 最后活跃 / 是否当前） |
| DELETE | `/api/sessions/{sessionId}` | — | 下线指定设备；`sessionId=current` 等同登出 |
| PUT | `/api/users/me/password` | — | 改密码，校验原密码，成功后强制下线其他会话 |
| POST | `/api/verification-codes` | — | 发送邮箱/手机号验证码，`201`；同目标 60 秒内限一次 |
| POST | `/api/verification-code-checks` | — | 校验验证码是否正确且未过期 |
| POST | `/api/users/me/totp-secret` | — | 生成 TOTP 密钥，`201` 返回 otpauth URL |
| PUT | `/api/users/me/totp-secret` | — | 校验 TOTP，完成绑定 |

```json
POST /api/sessions
{ "account": "linzhiyuan@xingzhou.com", "password": "******", "loginType": "PASSWORD" }

→ 201
{
  "accessToken":"eyJ...", "refreshToken":"eyJ...", "expiresIn":7200,
  "user":{"id":12,"name":"林知远","teamRole":"OWNER"},
  "teams":[{"tenantId":1,"name":"星舟科技","planCode":"BUSINESS"}]
}
```

平台账号走同一入口，请求体带 `principalType=PLATFORM_ADMIN`，登录后只返回平台菜单，`teams` 为空数组。

```json
POST /api/verification-codes
{ "scene": "REGISTER", "channel": "EMAIL", "target": "newuser@xingzhou.com" }

→ 201 { "expiresIn": 300, "resendAfter": 60 }
```

**会话跟踪规则**：
- 每次登录写一条 `user_session`，`session_id` 写进 refresh token；Redis 只存当前有效 `session_id`，换设备登录不挤掉旧会话。
- 会话列表按 `last_active_at` 倒序，标记 `current`（与请求携带的 session 一致）。
- 改密码或管理员强制下线：把目标会话置 `REVOKED` 并删 Redis 键，旧 access token 到期自然失效。
- 会话过期由 `expires_at` + 定时任务兜底，不依赖用户主动登出。

---

## 3. RBAC：用户 / 角色 / 权限 / 菜单

三层 RBAC 结构一致，接口按域分组。**新增角色、改权限、改菜单都要写审计并 `INCR tc:rbac:ver:{tenantId}`。**

### 3.1 权限判定（三域共用）

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/users/me/permissions` | — | 权限码集合 + 数据范围 + rbacVersion |
| GET | `/api/users/me/menus` | — | 当前主体可见菜单树，按 `projectId` 裁剪 |
| POST | `/api/users/me/permission-checks` | — | 批量校验权限码，供按钮级控制 |
| GET | `/api/permissions?scope=PROJECT` | 各域 `*:view` | 权限目录，按 `scope` 过滤 |

```json
GET /api/users/me/permissions?projectId=3

→ 200
{
  "principalType":"TENANT_MEMBER",
  "tenantRoles":["TENANT_ADMIN"],
  "projectRoles":["PROJECT_LEAD"],
  "permissions":[
    "team:member:view","team:member:invite","team:project:create",
    "project:task:view","project:task:assign","project:task:verify"
  ],
  "dataScope":"PROJECT",
  "rbacVersion":18
}
```

```json
POST /api/users/me/permission-checks
{ "permissions":["project:task:verify","team:billing:pay"], "projectId":3 }

→ 200 { "project:task:verify":true, "team:billing:pay":false }
```

> `permissions` 是**并集**：团队角色权限 ∪ 当前项目角色权限。切到另一个项目要重新取，不能复用。

### 3.2 平台域 RBAC `/api/platform`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/admins` | `platform:admin:view` | 平台账号列表 |
| POST | `/api/platform/admins` | `platform:admin:manage` | 新建账号，只能绑客服角色 |
| PUT | `/api/platform/admins/{id}` | `platform:admin:manage` | 改姓名/邮箱 |
| PUT | `/api/platform/admins/{id}/status` | `platform:admin:manage` | 启停（软停用，保留审计） |
| PUT | `/api/platform/admins/{id}/roles` | `platform:admin:manage` | 改角色；超管只能转让 |
| GET | `/api/platform/roles` | `platform:role:view` | 角色列表 + 权限数 + 账号数 |
| POST | `/api/platform/roles` | `platform:role:manage` | 新建角色 |
| PUT | `/api/platform/roles/{id}` | `platform:role:manage` | 改名称/数据范围 |
| DELETE | `/api/platform/roles/{id}` | `platform:role:manage` | 停用；内置与已绑定角色拒绝 |
| PUT | `/api/platform/roles/{id}/permissions` | `platform:role:manage` | 覆盖式绑定权限码 |
| PUT | `/api/platform/roles/{id}/menus` | `platform:menu:manage` | 覆盖式绑定菜单 |
| PATCH | `/api/platform/roles/{id}` | `platform:role:manage` | 局部改：`{"status":0}` 停用 / `{"status":1}` 启用 |
| PATCH | `/api/platform/menus/{id}` | `platform:menu:manage` | 局部改：`{"visible":0}` 隐藏 / 改排序 |
| GET | `/api/platform/permissions` | `platform:permission:view` | 权限目录（按 group 分组） |
| POST | `/api/platform/permissions` | `platform:permission:manage` | 新增权限码，唯一校验 |
| PUT | `/api/platform/permissions/{id}` | `platform:permission:manage` | 改名/停用；被引用时不能改码 |
| GET | `/api/platform/menus` | `platform:menu:view` | 菜单树 |
| POST | `/api/platform/menus` | `platform:menu:manage` | 新建菜单 |
| PUT | `/api/platform/menus/{id}` | `platform:menu:manage` | 改名称/路由/排序/可见 |
| DELETE | `/api/platform/menus/{id}` | `platform:menu:manage` | 有子菜单或已绑角色时拒绝 |

```json
PUT /api/platform/roles/2/permissions
{ "permissions":["platform:dashboard:view","platform:tenant:list"], "version":3 }

→ 200 { "roleId":2, "permCount":2, "rbacVersion":19 }
→ 409 { "code":409, "message":"权限码 scope 不匹配：team:member:invite 属于 TENANT" }
```

**平台侧硬规则**：
- `PLATFORM_SUPER_ADMIN` 的权限集恒等于 `permission(scope=PLATFORM)` 全量，不允许单独增删；
- 超管账号唯一，改绑只能通过 `POST /api/platform/admins/{id}/transfer`；
- 客服角色不能获得 `platform:role:manage`、`platform:permission:manage`、`platform:menu:manage`、`platform:admin:manage`、`platform:finance:profit:view`、`platform:order:refund:approve` 六项。

### 3.3 租户域 RBAC `/api/teams/{teamId}`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/teams/{id}/roles` | `team:role:view` | 团队角色 + 权限数 + 成员数 |
| POST | `/api/teams/{id}/roles` | `team:role:manage` | 新建自定义角色（受套餐 `custom_role_limit`） |
| PUT | `/api/teams/{id}/roles/{roleId}` | `team:role:manage` | 改名称/数据范围 |
| DELETE | `/api/teams/{id}/roles/{roleId}` | `team:role:manage` | 内置角色与已绑定角色拒绝 |
| PUT | `/api/teams/{id}/roles/{roleId}/permissions` | `team:role:manage` | 覆盖式绑定 `scope=TENANT` 权限 |
| PUT | `/api/teams/{id}/roles/{roleId}/menus` | `team:menu:manage` | 覆盖式绑定团队菜单 |
| GET | `/api/teams/{id}/menus` | `team:workbench:view` | 团队菜单树（含当前可见性） |
| PUT | `/api/teams/{id}/menus/{menuId}` | `team:menu:manage` | 改可见性/排序 |
| PUT | `/api/teams/{id}/members/{memberId}/roles` | `team:member:role:assign` | 改成员团队角色（内置身份同步） |

```json
PUT /api/teams/1/members/9/roles
{ "roles":["TENANT_MEMBER"] }

→ 200 { "memberId":9, "teamRole":"MEMBER", "roles":["TENANT_MEMBER"] }
```

**租户侧硬规则**：
- `TENANT_OWNER` 有且只有一个，改绑走 `POST /api/teams/{id}/ownership-transfers`（创建一次转让）；
- `team_role`（内置身份）与 `tenant_member_role` 必须同事务更新，前者供唯一约束与快速判定；
- 自定义角色上限取套餐 `custom_role_limit`（Starter 2 / Team 5 / Business 10 / Enterprise 不限）；
- 不能授予 `scope=PLATFORM` 或 `scope=PROJECT` 的权限码。

### 3.4 项目域 RBAC `/api/projects/{projectId}`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/projects/{id}/roles` | `project:role:view` | 项目角色 + 权限数 + 成员数 |
| POST | `/api/projects/{id}/roles` | `project:role:manage` | 新建自定义角色（受模板开放范围） |
| PUT | `/api/projects/{id}/roles/{roleId}` | `project:role:manage` | 改名称/数据范围 |
| DELETE | `/api/projects/{id}/roles/{roleId}` | `project:role:manage` | 内置与已绑定角色拒绝 |
| PUT | `/api/projects/{id}/roles/{roleId}/permissions` | `project:role:manage` | 覆盖式绑定 `scope=PROJECT` 权限 |
| PUT | `/api/projects/{id}/roles/{roleId}/menus` | `project:menu:manage` | 覆盖式绑定项目菜单 |
| GET | `/api/projects/{id}/menus` | `project:view` | 项目菜单树 |
| PUT | `/api/projects/{id}/menus/{menuId}` | `project:menu:manage` | 改可见性/排序 |
| PUT | `/api/projects/{id}/members/{memberId}/roles` | `project:role:manage` | 授项目角色（一人可多角色） |
| GET | `/api/projects/{id}/members` | `project:member:view` | 成员 + 项目角色 + 负载 |

```json
PUT /api/projects/3/members/18/roles
{ "roles":["PROJECT_LEAD"] }

→ 200
{
  "memberId":18, "projectId":3,
  "roles":["PROJECT_LEAD"],
  "permCount":12,
  "note":"权限仅在项目 3 内生效，不继承到其他项目"
}
```

**项目侧硬规则**：
- 项目角色只能绑 `scope=PROJECT` 的权限码；
- 自定义角色的权限不能超出模板开放范围（`project_template.content_json.openPermissions`）；
- 项目负责人必须是项目成员，且至少保留一个 `PROJECT_LEAD`；
- 成员移出项目时，同事务删除 `project_member_role`，历史任务保留但转派。

### 3.5 三域边界

| 层级 | 管什么 | 不能做什么 |
| --- | --- | --- |
| 平台域 | 平台账号、平台角色/权限/菜单、租户与计费 | 不进入租户业务正文；不能代替租户配项目角色 |
| 租户域 | 团队成员、团队角色/菜单、项目创建与归档 | 不能改项目内角色；不能给成员授平台权限 |
| 项目域 | 项目角色/菜单、任务与计划权限 | 不能跨项目叠加；不能改团队成员身份 |

---

## 4. 核心业务：团队 → 项目 → 阶段 → 任务

### 4.1 团队与成员 `/api/teams`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/teams` | — | 开通团队，创建者成为 OWNER |
| GET | `/api/teams/{id}` | `team:workbench:view` | 团队详情 + 席位 |
| GET | `/api/teams/{id}/members` | `team:member:view` | 成员列表（团队角色 + 项目角色） |
| POST | `/api/teams/{id}/invitations` | `team:member:invite` | 生成邀请，7 天有效 |
| POST | `/api/invitations/{token}/accept` | — | 接受邀请，占席位 |
| POST | `/api/invitations/{token}/resend` | `team:member:invite` | 重发邀请（客服可代发） |
| PUT | `/api/teams/{id}/members/{memberId}/role` | `team:member:role:assign` | 改团队内置身份 |
| DELETE | `/api/teams/{id}/members/{memberId}` | `team:member:remove` | 移除成员（先校验负责人转派） |
| POST | `/api/teams/{id}/transfer` | `team:settings:transfer` | 转让所有权，OWNER 唯一 |

```json
POST /api/teams/1/invitations
{ "email":"zhaoming@xingzhou.com", "name":"赵明", "teamRole":"MEMBER" }

→ 200
{ "code":0, "data":{
  "inviteId":18, "token":"iv_9f3a...", "expireTime":"2026-12-07T18:00:00",
  "inviteUrl":"https://app.teamcollab.cn/invite/iv_9f3a..."
}}
→ 409 { "code":409, "message":"席位已满（12/12），请先扩容或移除成员" }
```

### 4.2 项目与阶段 `/api/projects` `/api/phases`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/project-templates` | `team:project:view` | 可用模板列表（按套餐过滤） |
| POST | `/api/projects` | `team:project:create` | 直建（OWNER/ADMIN） |
| POST | `/api/projects/apply` | `team:project:apply` | 成员申请，审批后建 |
| GET | `/api/projects/{id}` | `project:view` | 详情 + 阶段摘要 + 进度 |
| PUT | `/api/projects/{id}` | `project:edit` | 改项目信息 |
| POST | `/api/projects/{id}/archive` | `team:project:archive` | 归档，全项目只读 |
| POST | `/api/projects/{id}/phases` | `project:phase:manage` | 新建阶段，设阶段负责人 |
| POST | `/api/phases/{id}/submit` | `project:phase:manage` | 提交阶段验收 |
| POST | `/api/phases/{id}/accept` | `project:phase:accept` | 项目负责人确认完成 |

### 4.3 任务 `/api/tasks`

任务的状态迁移全部落成**子资源**，路径里不出现 `submit` / `verify` 这类动词。

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/users/me/tasks?status=&overdue=true` | — | **我的任务（跨项目）**，走 `idx_assignee_status` |
| GET | `/api/users/me/task-verifications` | — | **待我验收**，走 `idx_verifier_status` |
| POST | `/api/tasks` | `project:task:create` | 创建任务 + 完成条件（至少 1 条必选） |
| GET | `/api/tasks/{id}` | `project:task:view` | 详情 + 完成条件 + 事件时间线 |
| PUT | `/api/tasks/{id}` | `project:task:create` | 改内容（任务编排权含编辑） |
| PUT | `/api/tasks/{id}/assignee` | `project:task:assign` | 改派负责人，`{"assigneeId":18}` |
| POST | `/api/tasks/{id}/submission` | `project:task:submit` | 提交待确认，201；校验必选完成条件 |
| POST | `/api/tasks/{id}/verification` | `project:task:verify` | **验收通过**（不可自验），`{"result":"PASS"}` |
| POST | `/api/tasks/{id}/rejection` | `project:task:verify` | 退回，原因必填 |
| POST | `/api/tasks/{id}/reopening` | `project:task:verify` | 重开，重置完成条件 |
| POST | `/api/tasks/{id}/blockage` | `project:task:create` | 阻塞；`DELETE` 同一路径解除 |
| GET | `/api/tasks/{id}/comments` | `project:task:view` | 评论列表 |
| POST | `/api/tasks/{id}/comments` | `project:task:comment` | 评论 / @ |
| POST | `/api/tasks/{id}/dependencies` | `project:task:assign` | 加前置任务；服务层 DFS 检测多跳成环 |
| DELETE | `/api/tasks/{id}/dependencies/{depId}` | `project:task:assign` | 移除依赖 |
| GET | `/api/projects/{projectId}/gantt` | `project:task:view` | 甘特数据：任务 + 依赖边 + 关键路径 |
| GET | `/api/projects/{projectId}/tasks` | `project:task:view` | 项目任务看板列表，支持 `status`、`phaseId`、`cursorId`、`limit` |

```json
POST /api/tasks/96/submission
{ "conditionIds":[221,222,223], "version":3 }

→ 201 { "status":"SUBMITTED", "submittedAt":"2026-12-01T12:08:14+08:00" }
→ 409 { "code":409, "message":"必选完成条件未勾选：上传联调报告" }

POST /api/tasks/96/verification
{ "result":"PASS", "version":4 }

→ 409 { "code":409, "message":"不能验收自己提交的任务" }
```

**「我的任务」为什么单独开接口**：它跨项目、跨租户内的所有项目，`GET /api/tasks?assigneeId=me` 会让权限判断（用户能不能看别人的任务）混进列表接口。独立成 `/api/users/me/tasks` 后，主体恒为当前登录人，不需要传 `assigneeId`，也就没有越权空间。这也是 `task` 表需要 `(assignee_id, status, due_date)` 这条索引的原因——见 `docs/index-design.md` §2.1。

**项目看板与我的任务分开**：项目看板的主体是项目，必须带 `X-Project-Id`，走 `GET /api/projects/{projectId}/tasks`，权限由团队角色和项目角色合并判定；我的任务是当前登录人的跨项目列表，走 `/api/users/me/tasks`，两者不互相替代。

### 4.4 计划 `/api/plans`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/plans/weeks` | `project:plan:manage` | 新建周计划 |
| POST | `/api/plans/weeks/{id}/tasks` | `project:plan:manage` | 任务排入本周，写 `plan_item(plan_level='WEEK')`；唯一键挡住重复排入 |
| DELETE | `/api/plans/weeks/{id}/tasks/{taskId}` | `project:plan:manage` | 移出本周 |
| POST | `/api/plans/daily/{id}/tasks` | `project:plan:manage` | 任务排入某日，写 `plan_item(plan_level='DAY')` |
| POST | `/api/plans/weeks/{id}/publish` | `project:plan:manage` | 发布，同步成员日计划 |
| POST | `/api/plans/daily/generate` | `project:plan:manage` | 从周计划生成本人日计划 |
| POST | `/api/plans/daily/{id}/submit` | `project:plan:manage` | 提交日报，当天锁定 |
| POST | `/api/plans/daily/{id}/unlock` | `project:phase:accept` | 项目负责人解锁（只看不代填） |
| GET | `/api/plans` | `project:plan:view` | 项目/成员维度的计划列表 |

---

## 5. 审批单：申请 → 审批 → 执行

三张审批单共用一套模式：`POST /api/approvals/{type}` 申请 → `POST /api/approvals/{id}/approve|reject` 审批 → 服务端在同一本地事务内执行业务变更。

| 类型 | 申请接口 | 业务效果（批准后） | 表 |
| --- | --- | --- | --- |
| 项目申请 | `POST /api/projects/apply` | 服务端建项目，申请人自动成为负责人 | `project_apply` |
| 延期申请 | `POST /api/tasks/{id}/delay-apply` | 改 `task.due_date`，写 task_event | `task_delay_apply` |
| 退款审批 | `POST /api/billing/refunds` | 调用渠道退款，改订单状态 | `refund_order` |

```json
POST /api/approvals/{approvalId}/approve
{ "comment":"同意，注意补充联调报告", "version":0 }

→ 200
{ "code":0, "data":{
  "status":"APPROVED",
  "executed":{"type":"TASK_DELAY","taskId":96,"newDue":"2026-12-04"},
  "approverId":21
}}
→ 409 { "code":409, "message":"审批人不能与申请人相同" }
```

服务端保证四件事：**① 申请人≠审批人 ② 权限码校验 ③ 本地事务内执行业务变更 ④ 写审计与事件历史**。前端不能自己改状态。

### 5.1 项目申请（成员不能直接建项目）

```json
POST /api/projects/apply
{ "projectName":"搜索筛选接口重构", "goal":"提升检索命中率到 92%",
  "templateId":3, "memberIds":[18,23], "idempotencyKey":"apply-20261130-001" }

→ 200 { "code":0, "data":{"approvalId":7,"status":"PENDING","applicantId":18} }
```

### 5.2 延期申请

```json
POST /api/tasks/96/delay-apply
{ "newDue":"2026-12-04", "reason":"接口联调阻塞", "remedyPlan":"增加一次联调" }

→ 200 { "code":0, "data":{"approvalId":12,"delayDays":2,"applyTimes":1} }
→ 409 { "code":409, "message":"累计延期不得超过 2 次" }
```

### 5.3 退款审批（客服初审 + 超管终审）

```json
POST /api/billing/refunds
{ "orderNo":"ORD-20261130-031", "reason":"续费后团队缩减", "reasonCode":"SERVICE",
  "way":"ORIGINAL", "evidence":"..." }

→ 200 { "code":0, "data":{"refundNo":"RF-20261201-001","status":"REVIEWING"} }

POST /api/platform/refunds/RF-20261201-001/review     # platform:order:refund:review
→ 200 { "code":0, "data":{"status":"APPROVED","refundAmount":398.33} }

POST /api/platform/refunds/RF-20261201-001/approve    # platform:order:refund:approve
→ 200 { "code":0, "data":{"status":"REFUNDING","refundTradeNo":"WXRF..."} }
→ 409 { "code":409, "message":"终审人不能与初审人相同" }
```

---

## 6. 工单与客服 `/api/support`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/support/tickets` | `team:support:ticket:create` | 租户提交工单 |
| GET | `/api/support/tickets` | `team:support:ticket:view` / `platform:ticket:view` | 租户看自己的；客服看全部 |
| GET | `/api/support/tickets/{id}` | 同上 | 工单详情 + 回复 |
| POST | `/api/support/tickets/{id}/assign` | `platform:ticket:assign` | 分派客服 |
| POST | `/api/support/tickets/{id}/replies` | `platform:ticket:close` | 回复；`isInternal=true` 仅客服可见 |
| POST | `/api/support/tickets/{id}/resolve` | `platform:ticket:close` | 标记解决 |
| POST | `/api/support/tickets/{id}/close` | `platform:ticket:close` | 关闭并记 CSAT |
| POST | `/api/support/grants` | `platform:support:grant:request` | 申请业务只读授权（≤24h） |
| POST | `/api/support/grants/{id}/approve` | `team:settings:edit` | 租户批准（仅 OWNER/ADMIN） |
| DELETE | `/api/support/grants/{id}` | `team:settings:edit` | 租户提前撤销 |

```json
POST /api/support/grants
{ "ticketId":44, "scope":["project:view","project:task:view"],
  "reason":"排查任务状态不更新", "hours":24 }

→ 200 { "code":0, "data":{
  "grantId":38, "requestStatus":"REQUESTED",
  "tip":"需租户组长批准；生效后 24h 自动失效，全程写审计"
}}
→ 409 { "code":409, "message":"授权窗口不得超过 24 小时" }
```

> 客服只能申请 `*:view` 类只读权限，申请写权限直接 403。授权到期由 Redis TTL 生效，MySQL 状态由定时任务兜底置 `EXPIRED`。

---

## 6.1 协作与内容：群聊 / 项目文件 / 协作文档

三块都挂在项目下，权限码走项目域（`project:chat:*`、`project:file:*`、`project:doc:*`）。文档是**在线协作编辑**，不是上传附件。

> 架构选型、通信链路、存储方案、上传制品与协作文档的边界，见 `docs/collaboration-design.md`；本节只给接口契约。

### 群聊

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/projects/{projectId}/channels` | `project:chat:view` | 项目下的频道列表，默认 `group` |
| POST | `/api/projects/{projectId}/channels` | `project:chat:manage` | 新建话题群 |
| GET | `/api/channels/{channelId}/messages?beforeId=&size=20` | `project:chat:view` | 游标分页，倒序拉取 |
| POST | `/api/channels/{channelId}/messages` | `project:chat:send` | 发消息；`msgType=FILE` 时带 `attachmentId` |
| DELETE | `/api/channels/{channelId}/messages/{messageId}` | `project:chat:send` | 撤回，仅本人或项目负责人 |
| PUT | `/api/channels/{channelId}/read-cursor` | `project:chat:view` | 上报已读：`{"lastReadMessageId":1024}` |

> 未读数 = `COUNT(message.id > cursor.last_read_message_id)`，不存冗余计数，避免并发写放大。

**实时通道（上行 REST、下行 WebSocket）**：

| 项 | 约定 |
| --- | --- |
| 连接 | `ws://host/ws/chat?token={accessToken}`，握手即校验 JWT 与租户上下文 |
| 订阅 | 客户端发 `{"type":"SUBSCRIBE","channelId":12}`；服务端校验项目成员后加入房间 |
| 帧格式 | `{"type":"MESSAGE|RECALL|READ|KICK|PING","channelId":12,"payload":{...}}` |
| 心跳 | 服务端 30s ping，60s 无 pong 断开；客户端退避重连（1/2/4/8s，最多 5 次） |
| 补齐 | 重连后 `GET /messages?afterId={本地最大 id}` 拉增量，再恢复订阅 |
| 降级 | WS 升级失败时前端切 15s 轮询，界面提示"实时性降低" |

> 发送**不走** WS：必须落库、幂等、鉴权、写审计，走 REST 更可靠；WS 只负责把已落库的消息推给本地订阅者。多实例广播靠 Redis Pub/Sub `tc:chat:ch:{channelId}`，详见 `docs/collaboration-design.md` §2。

### 项目文件

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/projects/{projectId}/folders` | `project:file:view` | 目录树，一次性返回 |
| POST | `/api/projects/{projectId}/folders` | `project:file:manage` | 新建目录 |
| GET | `/api/folders/{folderId}/files` | `project:file:view` | 目录下文件列表 |
| POST | `/api/files/check-hash` | `project:file:upload` | 秒传预检：`{"fileHash":"..."}`，命中则直接建记录 |
| POST | `/api/folders/{folderId}/files` | `project:file:upload` | 上传确认：传完回调，写 `project_file` + 首个版本，`201` |
| POST | `/api/files/{fileId}/upload-tickets` | `project:file:upload` | 取预签名直传地址；>20MB 走分片（init/part/complete） |
| GET | `/api/files/{fileId}/download-url` | `project:file:view` | 签发 5 分钟有效的下载 URL |
| GET | `/api/files/{fileId}/preview-url` | `project:file:view` | 预览地址；Office 需异步转 PDF，未就绪返回 `202` |
| PUT | `/api/files/{fileId}/content` | `project:file:upload` | 覆盖上传，生成新的 `version_no` |
| GET | `/api/files/{fileId}/versions` | `project:file:view` | 历史版本列表，可下载任意版本 |
| DELETE | `/api/files/{fileId}` | `project:file:manage` | 逻辑删除，历史版本保留 |

### 项目协作文档（类飞书文档）

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/projects/{projectId}/docs` | `project:doc:view` | 文档树，只给标题/状态/更新时间，不含正文 |
| POST | `/api/projects/{projectId}/docs` | `project:doc:edit` | 新建文档，`201` |
| GET | `/api/docs/{docId}` | `project:doc:view` | 详情：块结构 `contentJson` + 渲染 HTML + 协作者 |
| PUT | `/api/docs/{docId}/content` | `project:doc:edit` | 保存草稿（整篇覆盖，带 `version` 乐观锁） |
| POST | `/api/docs/{docId}/versions` | `project:doc:edit` | 发布：落 `content_json` 快照，`version_no + 1` |
| GET | `/api/docs/{docId}/versions?from=&to=` | `project:doc:view` | 历史版本；带 from/to 时返回行级 diff |
| GET | `/api/docs/{docId}/comments` | `project:doc:view` | 行内评论，按 `blockId` 分组，含已解决 |
| POST | `/api/docs/{docId}/comments` | `project:doc:view` | 新建评论，可带 `blockId` / `replyToId` |
| PUT | `/api/docs/{docId}/comments/{commentId}` | `project:doc:view` | 标记解决 / 重新打开 |
| GET | `/api/projects/{projectId}/docs/search?q=` | `project:doc:view` | 全文检索，按项目隔离 |
| GET | `/api/docs/{docId}/export?format=md\|pdf\|docx` | `project:doc:view` | 单篇导出 |
| GET | `/api/projects/{projectId}/docs/export` | `project:doc:view` | 整库导出 zip，异步任务，完成发通知 |

**协同编辑通道（二进制帧，不走 JSON）**：

| 项 | 约定 |
| --- | --- |
| 连接 | `ws://host/ws/docs/{docId}?token={accessToken}`，与群聊共网关、不同 path |
| 协议 | Yjs `y-protocols`（sync / awareness 两类帧），服务端只转发与持久化 |
| 持久化 | 每 30 秒或每 200 次更新落一次 `content_json`；静止 5 秒强制落盘 |
| 在线状态 | `awareness` 广播光标、选区、昵称色，**不落库** |
| 权限 | 只读成员可订阅、不可提交；提交时服务端校验 `project:doc:edit` |
| 冲突 | CRDT 自动合并，**不返回 409**；断线期间的本地更新重连后补发 |

```json
PUT /api/docs/7/content
{ "contentJson": {"type":"doc","content":[...]}, "version": 12 }

→ 200 { "version": 13, "savedAt": "2026-12-01 12:05:33" }
```

```json
POST /api/channels/12/messages
{ "msgType": "TEXT", "content": "测试验收阶段本周收口", "replyToId": null }

→ 201 { "id": 4096, "senderId": 2, "msgType": "TEXT", "createTime": "2026-12-01 11:40:00" }
```

**五个硬规则**：
1. 群成员 = 项目成员，不单独建群成员表；成员移出项目自动失去历史消息可见权（仍保留消息本身）。
2. 消息只追加，撤回是 `is_deleted=1`，不物理删除，审计可查。
3. 文件重名冲突按「同目录不重名」处理，覆盖上传走版本而非新建。
4. 文件本体只存在对象存储，库里只留 `storage_key`；下载统一走签名 URL，不直连。
5. 文档只有「发布」才落历史版本，草稿保存只更新 `project_doc.content_json`，避免版本膨胀。

## 6.2 搜索、导出与运营处置（闭环补口）

### 全局搜索

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/search?q=&types=task,file,doc&projectId=` | 各域 `*:view` | 跨类型搜索，先按租户/项目过滤再校验成员 |

```json
GET /api/search?q=验收&types=task,doc&projectId=1

→ 200 {
  "total": 6,
  "items": [
    {"type":"TASK","id":96,"title":"整理阶段验收材料","highlight":"…阶段<b>验收</b>材料…","projectId":1},
    {"type":"DOC","id":7,"title":"验收标准","highlight":"…<b>验收</b>人不能是负责人…","projectId":1}
  ]
}
```

> 搜索只返回**当前主体有权看的对象**；ES 只做检索，权限在应用层二次校验，不能靠索引字段过滤当授权。

### 导出

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/exports` | 各域 `*:view` | 创建导出任务，`202` 返回 taskId |
| GET | `/api/exports` | 各域 `*:view` | 我的导出记录 |
| GET | `/api/exports/{id}` | 各域 `*:view` | 任务状态与进度 |
| GET | `/api/exports/{id}/download-url` | 各域 `*:view` | 签发 5 分钟下载 URL；文件 7 天过期 |

### 催收（平台域）

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/dunning-tasks?status=&stage=` | `platform:order:view` | 催收任务列表 |
| POST | `/api/platform/dunning-tasks/{id}/reminders` | `platform:order:manage` | 立即催一次，写 `remind_count` |
| PATCH | `/api/platform/dunning-tasks/{id}` | `platform:order:manage` | 跳过 / 恢复，需填 `note` |

### 通知模板与偏好

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET/POST | `/api/platform/notification-templates` | `platform:menu:manage` | 模板列表 / 新建 |
| PUT | `/api/platform/notification-templates/{id}` | `platform:menu:manage` | 改模板 / 启停 |
| GET | `/api/users/me/notification-preferences` | — | 我的偏好（场景 × 渠道） |
| PUT | `/api/users/me/notification-preferences` | — | 批量更新开关；站内信不可退订 |

### 租户注销与数据交付

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/teams/{teamId}/offboarding-requests` | — | OWNER 发起注销，`201` |
| GET | `/api/teams/{teamId}/offboarding-requests` | — | 查询进度 |
| PUT | `/api/teams/{teamId}/offboarding-requests/{id}` | `platform:tenant:manage` | 平台审批：驳回或同意 |
| GET | `/api/teams/{teamId}/offboarding-requests/{id}/data-package` | — | 数据包下载 URL，7 天有效 |

> 注销期间租户只读；物理删除有 30 天窗口，窗口内可撤回；全过程写 `operation_log`。

## 7. 消息与通知

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/conversations` | `team:workbench:view` | 我的会话列表 |
| GET | `/api/conversations/{id}/messages` | `team:workbench:view` | 消息分页（`before` 游标） |
| POST | `/api/conversations/{id}/messages` | `team:workbench:view` | 发消息（文本/文件/@） |
| POST | `/api/conversations/{id}/read` | `team:workbench:view` | 标记已读，清 Redis 未读数 |
| WS | `/api/chat/ws` | — | 实时消息推送 |
| GET | `/api/notices` | `team:notification:view` | 通知分页 / 未读筛选 |
| GET | `/api/notices/stream` | — | SSE 实时通知 |
| POST | `/api/notices/{id}/read` | `team:notification:view` | 单条已读 |
| GET | `/api/announcements` | `team:notice:view` | 平台公告与版本更新 |

消息落 MongoDB，未读数写 Redis `tc:unread`；通知落 MySQL（`event_id + receiver_id` 幂等）后 SSE 推送。

> IM 为二期能力，权限暂复用 `team:workbench:view`；上线时再拆 `team:chat:read` / `team:chat:send`（二期新增，当前不在权限目录中），届时先补 `permission` 表再改本文。

---

## 8. 平台域 `/api/platform`

平台级接口不带 `X-Tenant-Id`，仅平台管理员可调用；超管是权限并集。RBAC 相关接口见 3.2，这里只列租户、套餐、订单与审计。

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/tenants` | `platform:tenant:list` | 租户列表（含健康度） |
| GET | `/api/platform/tenants/{id}` | `platform:tenant:detail` | 租户元数据，不含业务正文 |
| POST | `/api/platform/tenants` | `platform:tenant:create` | 三步开通，生成唯一组长 |
| PUT | `/api/platform/tenants/{id}` | `platform:tenant:update` | 改名称/行业/套餐内容 |
| POST | `/api/platform/tenants/{id}/suspend` | `platform:tenant:suspend` | 停用（软，保留 30 天） |
| GET | `/api/platform/onboarding` | `platform:onboarding:view` | 开通进度与激活状态 |
| POST | `/api/platform/onboarding/{id}/resend` | `platform:onboarding:manage` | 重发激活邮件 |
| GET | `/api/platform/plans` | `platform:plan:view` | 套餐列表 |
| POST | `/api/platform/plans` | `platform:plan:manage` | 新建套餐 |
| PUT | `/api/platform/plans/{id}` | `platform:plan:manage` | 改权益内容 |
| PUT | `/api/platform/plans/{id}/price` | `platform:plan:manage` | 改价（超管独有，客服无此权限） |
| GET | `/api/platform/coupons` | `platform:plan:view` | 优惠券列表 |
| POST | `/api/platform/coupons` | `platform:plan:manage` | 发券 |
| GET | `/api/platform/orders` | `platform:order:view` | 订单列表 + 支付流水 |
| POST | `/api/platform/orders/{id}/close` | `platform:order:manage` | 关单 / 补单 / 重放回调 |
| POST | `/api/platform/refunds/{id}/review` | `platform:order:refund:review` | 退款初审（客服） |
| POST | `/api/platform/refunds/{id}/approve` | `platform:order:refund:approve` | 退款终审（超管，初审后） |
| GET | `/api/platform/finance/revenue` | `platform:finance:revenue:view` | MRR/ARR 收入指标 |
| GET | `/api/platform/finance/profit` | `platform:finance:profit:view` | 成本/毛利/净利（超管独有） |
| GET | `/api/platform/invoices` | `platform:finance:invoice:view` | 发票列表 |
| POST | `/api/platform/invoices` | `platform:finance:invoice:issue` | 开票 |
| POST | `/api/platform/invoices/{id}/void` | `platform:finance:invoice:issue` | 红冲 |
| POST | `/api/platform/reconcile` | `platform:order:manage` | 触发渠道对账 |
| GET | `/api/platform/audit-logs` | `platform:audit:view` | 审计检索（只读） |
| POST | `/api/platform/audit-logs/export` | `platform:audit:view` | 导出取证（二次确认） |
| POST | `/api/platform/messages` | `platform:message:send` | 公告与消息触达 |

> 权限归并说明：发券并入 `platform:plan:manage`（套餐与券一体）、红冲并入 `platform:finance:invoice:issue`、渠道对账并入 `platform:order:manage`、审计导出并入 `platform:audit:view`（导出需二次确认并写审计）。本文不引入 `permission` 表之外的权限码。

**财务可见性**：收入指标（`revenue:view`）客服可见，用于处理订单咨询；成本与净利（`profit:view`）只给超管。两者是数据范围差异，不是菜单差异，服务端二次校验。

---

## 9. 统计与工作台 `/api/reports`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/reports/workbench` | — | 我的工作台（今日安排 / 待验收 / 逾期） |
| GET | `/api/reports/projects/{id}/overview` | `project:view` | 项目概览（进度 / 阶段） |
| GET | `/api/reports/projects/{id}/members` | `project:member:view` | 成员负载（周计划统计） |
| GET | `/api/reports/overdue` | `project:task:view` | 逾期任务清单（含自动关闭预警） |

---

## 10. 接口到业务模块的映射

编号规则沿用规划：**BR → F → P → M → API → AC**。新增需求至少打通一条链。

| 模块 | 核心接口 | 验收用例 |
| --- | --- | --- |
| M01 认证 | `/api/auth/login` | AC-01 |
| M02 RBAC | `/api/rbac/me` `/api/platform/roles/{id}/permissions` `/api/projects/{id}/members/{memberId}/roles` | AC-09 / AC-12 |
| M05 团队席位 | `POST /api/teams/{id}/invitations` | AC-02 |
| M06 项目模板 | `POST /api/projects` / `POST /api/projects/apply` | AC-03 |
| M07–M08 阶段任务 | `POST /api/tasks/{id}/submit` `/verify` | AC-04 / AC-05 |
| M09 计划 | `POST /api/plans/daily/{id}/submit` | AC-06 |
| M11 通知 | `GET /api/notices/stream` | AC-07 |
| M04 审计 | `GET /api/platform/audit-logs` | AC-10 |
| M15 计费 | `POST /api/billing/orders` + 回调 | AC-11 |

## 11. 落地顺序

1. **认证 + RBAC 骨架**：`/api/auth/*`、`/api/rbac/me`、三域角色/权限/菜单只读接口
2. **租户与项目**：团队、成员、邀请、项目与阶段
3. **任务与计划**：任务 CRUD、提交/验收、周/日计划
4. **审批单**：项目申请、延期、退款三段式
5. **商业化**：订单、支付回调、退款、发票、对账
6. **客服与审计**：工单、只读授权、审计检索
7. **RBAC 写接口**：角色/权限/菜单的增删改，最后开放（避免前期误配）

每一步都要先写 OpenAPI，再用 `02-verify.sql` 校验权限码是否已存在，最后接前端。

---

## 12. 线 3 实现补充接口（已落地，回写契约）

> 下列接口是开发线 3 时**契约未覆盖但实现必需**的补充，已按"改了接口就同步文档"的纪律回写。
> 原有接口一律未改名、未改语义；这里只增不改。

### 12.1 租户账单

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/billing/subscription` | `team:billing:view` | 当前权益（`tenant_subscription` 最新 ACTIVE 快照） |
| GET | `/api/billing/subscription/history?limit=` | `team:billing:view` | 权益变更历史，客服排障用 |
| POST | `/api/billing/orders` | `team:billing:pay` | 下单；金额服务端重算，请求体不含金额 |
| GET | `/api/billing/orders?status=&orderType=` | `team:billing:view` | 我的订单 |
| GET | `/api/billing/orders/{orderNo}` | `team:billing:view` | 订单详情（含累计已退） |
| GET | `/api/billing/invoices?status=` | `team:billing:view` | 我的发票 |
| GET | `/api/billing/refunds/{refundNo}/refundable` | `team:billing:view` | 该单还可退多少 |

> 说明：`/api/billing/orders` 与既有 `/api/billing/refunds` 保持同一前缀风格，
> 未采用 dev-plan 中概指的 `/api/orders`。

### 12.2 平台商业化补充

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/plans/{id}` | `platform:plan:view` | 套餐详情 |
| GET | `/api/platform/refunds?tenantId=&status=` | `platform:order:view` | 退款工作台 |
| GET | `/api/platform/refunds/{refundNo}` | `platform:order:view` | 退款详情 |
| POST | `/api/platform/refunds` | `platform:order:refund:review` | 客服代客户申请退款（`applicant_type=PLATFORM_ADMIN`） |
| GET | `/api/platform/reconcile/diffs?status=&channel=` | `platform:order:view` | 对账差异池 |
| PATCH | `/api/platform/reconcile/diffs/{id}` | `platform:order:manage` | 处理差异（必须填说明，留处理人） |
| GET | `/api/platform/reconcile/open-count` | `platform:order:view` | 未处理差异数 |

### 12.3 客服、通知与审计补充

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/support/tickets/all?tenantId=&status=&assigneeId=` | `platform:ticket:view` | 客服工单台（跨租户） |
| POST | `/api/support/tickets/{id}/staff-replies` | `platform:ticket:close` | 客服回复，`isInternal=true` 为内部备注 |
| GET | `/api/support/grants` | `team:settings:edit` | 本租户授权台账 |
| GET | `/api/support/grants/by-ticket/{ticketId}` | `platform:support:grant:view` | 某工单下的授权记录 |
| GET | `/api/notices/unread-count` | `team:notification:view` | 未读数（红点） |
| POST | `/api/notices/read-all` | `team:notification:view` | 全部已读 |
| GET | `/api/audit-logs?logType=&action=&from=&to=` | `team:audit:view` | 租户审计检索（租户由登录态决定） |
| POST | `/api/audit-logs/export?confirm=true` | `team:audit:export` | 租户审计导出（二次确认） |

> `/api/platform/audit-logs/export?confirm=true` 与原契约 `POST /api/platform/audit-logs/export` 一致，
> 只是把"二次确认"落到 `confirm` 参数上，缺省 `false` 时返回 400。

### 12.4 文件与存储补充

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/files/upload-confirmations` | `project:file:upload` | 上传确认（落元数据 + 新版本），与 `/api/folders/{id}/files` 等价 |
| POST | `/api/files/{fileId}/versions/{versionNo}/rollback` | `project:file:manage` | 回滚到历史版本（只改指针） |
| GET | `/api/storage/objects?key=&exp=&name=&sign=` | 签名即凭证 | 签名下载，5 分钟有效，免登录 |
| PUT | `/api/storage/upload?key=&exp=&sign=` | 签名即凭证 | 本地实现的直传入口；接 OSS 后前端直传，不再调用 |

> `/api/storage/*` 与 `/api/payment-notifies`、`/api/refund-notifies` 一样在
> `SecurityConfig` 与 `JwtAuthenticationFilter` 的白名单里，身份由签名/验签保证。

### 12.5 待补权限码（跨线依赖，本次不新增）

以下权限码在 `permission` 表（79 条）中**尚不存在**，但 `§6.1` 已引用：

```
project:chat:view / project:chat:send / project:chat:manage
project:file:view / project:file:upload / project:file:manage
project:doc:view  / project:doc:edit
```

线 3 已按上述编码实现 `@RequirePerm`；**在 permission 表补齐这 8 条之前，这些接口会返回 403**。
补齐方式：在 `03-seed.sql` 的项目域权限段追加 8 条（scope=PROJECT），再给项目模板角色授权。

### 12.6 实现期修正（已生效）

| 原契约 | 实际实现 | 原因 |
| --- | --- | --- |
| `POST /api/files/{fileId}/upload-tickets` | `POST /api/files/projects/{projectId}/upload-tickets?folderId=&fileName=` | 新文件此刻还没有 fileId，路径参数实际是目录 ID，语义会误导调用方 |
| 无租户套餐接口 | `GET /api/billing/plans`（`team:billing:view`） | 购买页要展示价目表，而 `/api/platform/plans` 只有平台权限 |

---

## 13. WebSocket 协议（线 3）

HTTP 之外有两条长连接通道。浏览器的 WebSocket 不能自定义请求头，**token 只能放 query**，
所以 access token 必须是短期的（当前 2 小时），不能用 refresh token 建连。

### 13.1 群聊推送 `/ws/chat?token=<accessToken>`

服务端 → 客户端：

| type | 含义 | 附加字段 |
| --- | --- | --- |
| `CONNECTED` | 握手成功，客户端可停止重连退避 | `memberId` |
| `SUBSCRIBED` / `UNSUBSCRIBED` | 订阅/退订结果 | `channelId` |
| `PONG` | 心跳响应 | — |
| `ERROR` | 控制帧错误 | `message` |
| `MESSAGE` | 有新消息（只给 id，正文走 REST 增量拉取） | `channelId`、`messageId`、`senderId`、`msgType` |
| `RECALL` | 消息被撤回 | `channelId`、`messageId` |

客户端 → 服务端：

```json
{ "type": "SUBSCRIBE", "channelId": 123 }
{ "type": "UNSUBSCRIBE", "channelId": 123 }
{ "type": "PING" }
```

约定：

- **发送消息不走 WS**，走 `POST /api/channels/{channelId}/messages`。WS 只做下行，
  这样幂等（`clientMsgId`）、限流与审计都在 HTTP 链路上生效。
- 收到 `MESSAGE` 后客户端应调 `GET /messages?afterId=<本地最大 id>` 补齐正文，
  避免"推送体"与"REST 体"两套结构不一致。
- 心跳 25 秒一次；服务端空闲超时 5 分钟。断线重连需重新 `SUBSCRIBE`（前端 composable 已自动补订阅）。

### 13.2 文档协同 `/ws/docs?token=<accessToken>&docId=<id>`

- 上行：Yjs 的 update 二进制帧；下行：同文档其他连接的帧（**不回给自己**）。
- 文本帧用于 awareness（光标、在线用户），同样原样转发。
- 单帧上限 1MB，超限直接断开（多半是客户端把整篇当增量发了）。
- 服务端不跑 Yjs：CRDT 合并发生在客户端，持久化走 `PUT /api/docs/{docId}/content`。
  因此断线期间的增量服务端不补，客户端重连后以 REST 拉回的最新内容为基准重新合并。
