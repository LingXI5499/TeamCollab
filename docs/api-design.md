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

### 统一响应

```json
{ "code": 0, "message": "ok", "data": {}, "traceId": "a1b2c3" }
```

分页：`{ "pageNum":1, "pageSize":20, "total":135, "list":[] }`

**安全约定**：403 不区分「资源不存在」和「无权限」，统一返回 40300，避免探测。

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

| 码 | 含义 | 典型场景 |
| --- | --- | --- |
| 40001 | 参数校验失败 | 完成条件为空、延期原因未填 |
| 40300 | 无权限 / 资源不存在（不区分） | 越权访问 |
| 40301 | 租户上下文缺失 | 未带 `X-Tenant-Id` |
| 40302 | 跨租户访问 | 用 A 团队 Token 查 B 团队 |
| 40901 | 席位已满 | 第 N+1 人接受邀请 |
| 40902 | 完成条件未满足 | 必选项没勾完就提交 |
| 40903 | 日计划已锁定 | 提交后改计划项 |
| 40904 | 状态机不允许 | `TODO` 直接跳 `DONE` |
| 40905 | 审批人=申请人 | 自批自审 |
| 40906 | 超出次数/时限 | 延期累计>2 次、授权>24h |
| 40907 | 乐观锁冲突 | task.version 不匹配 |
| 40908 | 角色/权限被引用，不能删 | 删除仍绑定成员的角色 |
| 40909 | 权限码不存在或 scope 不匹配 | 给项目角色绑 `team:*` |

---

## 2. 认证与账号 `/api/auth`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | — | 登录，返回双 Token + 我的团队 |
| POST | `/api/auth/logout` | — | 拉黑 refresh token |
| POST | `/api/auth/refresh` | — | 刷新 access token |
| GET | `/api/auth/me` | — | 当前用户 + 团队角色 + 项目角色列表 |
| GET | `/api/auth/teams` | — | 我加入的团队 |
| PUT | `/api/auth/password` | — | 改密码，成功后强制下线 |
| POST | `/api/auth/2fa/enable` | — | 开启双因子，返回 otpauth URL |
| POST | `/api/auth/2fa/verify` | — | 校验 TOTP，完成绑定 |

```json
POST /api/auth/login
{ "account": "linzhiyuan@xingzhou.com", "password": "******", "loginType": "PASSWORD" }

→ 200
{ "code":0, "data":{
  "accessToken":"eyJ...", "refreshToken":"eyJ...", "expiresIn":7200,
  "user":{"id":12,"name":"林知远","teamRole":"OWNER"},
  "teams":[{"tenantId":1,"name":"星舟科技","planCode":"BUSINESS"}]
}}
```

平台账号走同一入口，用 `principalType=PLATFORM_ADMIN` 区分，登录后只返回平台菜单，不返回团队列表。

---

## 3. RBAC：用户 / 角色 / 权限 / 菜单

三层 RBAC 结构一致，接口按域分组。**新增角色、改权限、改菜单都要写审计并 `INCR tc:rbac:ver:{tenantId}`。**

### 3.1 权限判定（三域共用）

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/rbac/me` | — | 当前主体的权限码集合 + 菜单树 + 数据范围 |
| POST | `/api/rbac/check` | — | 批量校验权限码，供前端按钮级控制 |
| GET | `/api/rbac/permissions` | 各域 `*:view` | 权限目录，按 `scope` 过滤 |
| GET | `/api/rbac/menus` | 各域 `*:view` | 当前主体可见菜单树 |

```json
GET /api/rbac/me?tenantId=1&projectId=3

→ 200
{ "code":0, "data":{
  "principalType":"TENANT_MEMBER",
  "tenantRoles":["TENANT_ADMIN"],
  "projectRoles":["PROJECT_LEAD"],
  "permissions":[
    "team:member:view","team:member:invite","team:project:create",
    "project:task:view","project:task:assign","project:task:verify"
  ],
  "dataScope":"PROJECT",
  "menuTree":[{"code":"team:workbench","name":"工作台","children":[]}],
  "rbacVersion":18
}}
```

```json
POST /api/rbac/check
{ "perms":["project:task:verify","team:billing:pay"], "projectId":3 }

→ 200 { "code":0, "data":{"project:task:verify":true,"team:billing:pay":false} }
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

→ 200 { "code":0, "data":{"roleId":2,"permCount":2,"rbacVersion":19} }
→ 40909 { "code":40909, "message":"权限码 scope 不匹配：team:member:invite 属于 TENANT" }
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

→ 200 { "code":0, "data":{"memberId":9,"teamRole":"MEMBER","roles":["TENANT_MEMBER"]} }
```

**租户侧硬规则**：
- `TENANT_OWNER` 有且只有一个，改绑走 `POST /api/teams/{id}/transfer`；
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
{ "code":0, "data":{
  "memberId":18, "projectId":3,
  "roles":["PROJECT_LEAD"],
  "permCount":12,
  "note":"权限仅在项目 3 内生效，不继承到其他项目"
}}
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
→ 40901 { "code":40901, "message":"席位已满（12/12），请先扩容或移除成员" }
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

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/tasks` | `project:task:create` | 创建任务 + 完成条件（至少 1 条必选） |
| GET | `/api/tasks/{id}` | `project:task:view` | 详情 + 完成条件 + 事件时间线 |
| PUT | `/api/tasks/{id}` | `project:task:create` | 改内容（任务编排权含编辑） |
| POST | `/api/tasks/{id}/assign` | `project:task:assign` | 改派负责人 |
| POST | `/api/tasks/{id}/submit` | `project:task:submit` | 提交待确认，校验必选完成条件 |
| POST | `/api/tasks/{id}/verify` | `project:task:verify` | **验收完成**（不可自验） |
| POST | `/api/tasks/{id}/return` | `project:task:verify` | 退回，原因必填 |
| POST | `/api/tasks/{id}/reopen` | `project:task:verify` | 重开，重置完成条件 |
| POST | `/api/tasks/{id}/block` | `project:task:create` | 阻塞 / 解除 |
| POST | `/api/tasks/{id}/comments` | `project:task:comment` | 评论 / @ |
| POST | `/api/tasks/{id}/dependencies` | `project:task:assign` | 加前置任务，写 `task_dependency`；服务层 DFS 检测多跳成环 |
| DELETE | `/api/tasks/{id}/dependencies/{depId}` | `project:task:assign` | 移除依赖 |
| GET | `/api/projects/{projectId}/gantt` | `project:task:view` | 甘特数据：任务 + 依赖边 + 关键路径 |

> 规划 V1.2 里写的是 `/confirm`，本设计统一为 `/verify`（与原型规则页「验收」口径一致）。迁移期两个路径都保留。

```json
POST /api/tasks/96/submit
{ "conditionIds":[221,222,223], "version":3 }

→ 200  { "code":0, "data":{"status":"SUBMITTED","submittedAt":"..."} }
→ 40902 { "code":40902, "message":"必选完成条件未勾选：上传联调报告" }

POST /api/tasks/96/verify
{ "result":"PASS", "version":4 }

→ 40905 { "code":40905, "message":"不能验收自己提交的任务" }
```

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
→ 40905 { "code":40905, "message":"审批人不能与申请人相同" }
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
→ 40906 { "code":40906, "message":"累计延期不得超过 2 次" }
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
→ 40905 { "code":40905, "message":"终审人不能与初审人相同" }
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
→ 40906 { "code":40906, "message":"授权窗口不得超过 24 小时" }
```

> 客服只能申请 `*:view` 类只读权限，申请写权限直接 40300。授权到期由 Redis TTL 生效，MySQL 状态由定时任务兜底置 `EXPIRED`。

---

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
