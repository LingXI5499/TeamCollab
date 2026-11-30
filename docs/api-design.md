# TeamCollab 接口设计 V1.2

> 契约先行：先定 OpenAPI，再写页面；前端用 mock 并行。接口变更必须同步 `docs/TeamCollab-开发规划-V1.2.html` 第 09 节与本文件。
> 命名统一：`/api` 前缀（不混用 `/api/v1`），资源名复数，动作用子路径 `/{id}/动作`。

## 0. 三个概念先分清（接口为什么要这样分）

| 概念 | 本质 | 谁发起 | 谁处理 | 是否改变业务数据 | 对应实体 |
| --- | --- | --- | --- | --- | --- |
| **工单** Support Ticket | 服务求助 | 租户成员 / 客服代建 | 平台客服 | 否，只记服务过程 | `support_ticket` `support_ticket_reply` |
| **审批单** Approval | 业务决策授权 | 成员 / 负责人 / 客户 | 组长 / 管理员 / 超管 | 是，批准后服务端执行 | `project_apply` `task_delay_apply` `refund_order` |
| **核心业务** Core | 团队协作交付 | 全体成员 | 角色分工 | 是，日常 CRUD | `project` `phase` `task` `plan` |

关键区别：**审批单是"等别人点头才生效"的业务动作**，接口上必须做成「申请 → 审批 → 执行」三段，且服务端保证申请人与审批人分离；**工单只是求助记录**，处理过程不写回业务表（需要看业务正文时走只读授权）。

## 1. 通用约定

### 请求头

| Header | 必填 | 说明 |
| --- | --- | --- |
| `Authorization: Bearer {token}` | 是 | JWT access token，2 小时有效 |
| `X-Tenant-Id` | 业务接口必填 | 租户 ID；平台域接口不传 |
| `X-Idempotency-Key` | 写接口建议 | 幂等键，Redis `tc:idem` 24h |
| `X-Trace-Id` | 否 | 链路追踪，缺省服务端生成 |

### 统一响应

```json
{ "code": 0, "message": "ok", "data": {}, "traceId": "a1b2c3" }
```

分页：`{ "pageNum":1, "pageSize":20, "total":135, "list":[] }`

**安全约定**：403 不区分"资源不存在"和"无权限"，统一返回 40300，避免探测。

### 三层校验（每个写接口都要过）

1. **菜单**：控导航可见，不作为授权依据
2. **权限码**：`@RequirePerm("task:verify")` 控接口
3. **数据范围**：项目负责人 / 任务负责人二次校验，前端隐藏按钮不算数

任一层失败写审计。权限码命名：`资源:动作`，如 `project:apply` `task:verify` `member:invite`。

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

---

## 3. 核心业务：团队 → 项目 → 阶段 → 任务

### 3.1 团队与成员 `/api/teams`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/teams` | — | 开通团队，创建者成为 OWNER |
| GET | `/api/teams/{id}` | `team:read` | 团队详情 + 席位 |
| GET | `/api/teams/{id}/members` | `member:read` | 成员列表（团队角色 + 项目角色） |
| POST | `/api/teams/{id}/invitations` | `member:invite` | 生成邀请，7 天有效 |
| POST | `/api/invitations/{token}/accept` | — | 接受邀请，占席位 |
| POST | `/api/invitations/{token}/resend` | `member:invite` | 重发邀请（客服可代发） |
| PUT | `/api/teams/{id}/members/{memberId}/role` | `member:role` | 改团队角色 |
| DELETE | `/api/teams/{id}/members/{memberId}` | `member:remove` | 移除成员（先校验负责人转派） |
| POST | `/api/teams/{id}/transfer` | `team:transfer` | 转让所有权，OWNER 唯一 |

```json
POST /api/teams/1/invitations
{ "email":"zhaoming@xingzhou.com", "name":"赵明", "teamRole":"MEMBER" }

→ 200
{ "code":0, "data":{
  "inviteId":18, "token":"iv_9f3a...", "expireTime":"2026-12-07T18:00:00",
  "inviteUrl":"https://app.teamcollab.cn/invite/iv_9f3a..."
}}
```

### 3.2 项目与阶段 `/api/projects` `/api/phases`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/project-templates` | `project:read` | 内置模板列表 |
| POST | `/api/projects` | `project:create` | 直建（组长/管理员） |
| GET | `/api/projects/{id}` | `project:read` | 详情 + 阶段摘要 + 进度 |
| PUT | `/api/projects/{id}` | `project:edit` | 改项目信息 |
| POST | `/api/projects/{id}/complete` | `project:complete` | 结项 |
| POST | `/api/projects/{id}/archive` | `project:archive` | 归档，全项目只读 |
| POST | `/api/projects/{id}/phases` | `phase:create` | 新建阶段 |
| POST | `/api/phases/{id}/submit` | `phase:submit` | 提交阶段验收 |
| POST | `/api/phases/{id}/accept` | `phase:accept` | 项目负责人确认完成 |

### 3.3 任务 `/api/tasks`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/tasks` | `task:create` | 创建任务 + 完成条件（至少 1 条必选） |
| GET | `/api/tasks/{id}` | `task:read` | 详情 + 完成条件 + 事件时间线 |
| PUT | `/api/tasks/{id}` | `task:edit` | 改内容（负责人/协作者） |
| POST | `/api/tasks/{id}/assign` | `task:assign` | 改派负责人 |
| POST | `/api/tasks/{id}/submit` | `task:submit` | 提交待确认，校验必选完成条件 |
| POST | `/api/tasks/{id}/verify` | `task:verify` | **验收完成**（不可自验） |
| POST | `/api/tasks/{id}/return` | `task:verify` | 退回，原因必填 |
| POST | `/api/tasks/{id}/reopen` | `task:verify` | 重开，重置完成条件 |
| POST | `/api/tasks/{id}/block` | `task:edit` | 阻塞 / 解除 |
| POST | `/api/tasks/{id}/comments` | `comment:create` | 评论 / @ |

> 规划 V1.2 里写的是 `/confirm`，本设计统一为 `/verify`（与原型规则页"验收"口径一致）。迁移时两个路径都保留一段时间做兼容。

```json
POST /api/tasks/96/submit
{ "conditionIds":[221,222,223], "version":3 }

→ 200  { "code":0, "data":{"status":"SUBMITTED","submittedAt":"..."} }
→ 40902 { "code":40902, "message":"必选完成条件未勾选：上传联调报告" }

POST /api/tasks/96/verify
{ "result":"PASS", "version":4 }

→ 40905 { "code":40905, "message":"不能验收自己创建或提交的任务" }
```

### 3.4 计划 `/api/plans`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/plans/weeks` | `plan:create` | 新建周计划 |
| POST | `/api/plans/weeks/{id}/tasks` | `plan:edit` | 任务排入本周（一个任务同一时间只在一个周计划） |
| POST | `/api/plans/weeks/{id}/publish` | `plan:publish` | 发布，同步成员日计划 |
| POST | `/api/plans/daily/generate` | `plan:create` | 从周计划生成本人日计划 |
| POST | `/api/plans/daily/{id}/submit` | `plan:submit` | 提交日报，当天锁定 |
| POST | `/api/plans/daily/{id}/unlock` | `plan:unlock` | 项目负责人解锁（只看不代填） |

---

## 4. 审批单：申请 → 审批 → 执行

三张审批单共用一套接口模式：`POST /api/approvals/{type}` 申请 → `POST /api/approvals/{id}/approve|reject` 审批 → 服务端在同一本地事务内执行业务变更。

| 类型 | 申请接口 | 业务效果（批准后） | 表 |
| --- | --- | --- | --- |
| 项目申请 | `POST /api/projects/apply` | 服务端建项目，申请人自动成为负责人 | `project_apply` |
| 延期申请 | `POST /api/tasks/{id}/delay-apply` | 改 `task.due_date`，写 task_event | `task_delay_apply` |
| 退款审批 | `POST /api/billing/refunds` | 调用渠道退款，改订单状态 | `refund_order` |

```json
通用审批接口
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

### 4.1 项目申请（成员不能直接建项目）

```json
POST /api/projects/apply
{ "projectName":"搜索筛选接口重构", "goal":"提升检索命中率到 92%",
  "templateId":3, "memberIds":[18,23], "idempotencyKey":"apply-20261130-001" }

→ 200 { "code":0, "data":{"approvalId":7,"status":"PENDING","applicantId":18} }
```

### 4.2 延期申请

```json
POST /api/tasks/96/delay-apply
{ "newDue":"2026-12-04", "reason":"接口联调阻塞", "remedyPlan":"增加一次联调" }

→ 200 { "code":0, "data":{"approvalId":12,"delayDays":2,"applyTimes":1} }
→ 40906 { "code":40906, "message":"累计延期不得超过 2 次" }
```

---

## 5. 工单与客服 `/api/support`

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/support/tickets` | `ticket:create` | 提交工单 |
| GET | `/api/support/tickets` | `ticket:read` | 工单列表（客服看全部，租户看自己的） |
| GET | `/api/support/tickets/{id}` | `ticket:read` | 工单详情 + 回复 |
| POST | `/api/support/tickets/{id}/assign` | `ticket:assign` | 分派客服 |
| POST | `/api/support/tickets/{id}/replies` | `ticket:reply` | 回复，`isInternal=true` 仅客服可见 |
| POST | `/api/support/tickets/{id}/resolve` | `ticket:resolve` | 标记解决 |
| POST | `/api/support/tickets/{id}/close` | `ticket:close` | 关闭 |
| POST | `/api/support/grants` | `grant:create` | 申请业务只读授权（≤24h） |
| DELETE | `/api/support/grants/{id}` | `grant:revoke` | 提前撤销授权 |

```json
POST /api/support/grants
{ "ticketId":44, "granteeId":31, "scope":["task:read","project:read"],
  "reason":"排查任务状态不更新", "hours":24 }

→ 200 { "code":0, "data":{
  "grantId":38, "effectiveTo":"2026-12-01T14:00:00",
  "tip":"到期自动失效，全程写审计；客服仅可读，不可改"
}}
→ 40906 { "code":40906, "message":"授权窗口不得超过 24 小时" }
```

---

## 6. 消息与通知

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/conversations` | `chat:read` | 我的会话列表 |
| GET | `/api/conversations/{id}/messages` | `chat:read` | 消息分页（`before` 游标） |
| POST | `/api/conversations/{id}/messages` | `chat:send` | 发消息（文本/文件/@） |
| POST | `/api/conversations/{id}/read` | `chat:read` | 标记已读，清 Redis 未读数 |
| WS | `/api/chat/ws` | — | 实时消息推送 |
| GET | `/api/notices` | `notice:read` | 通知分页 / 未读筛选 |
| GET | `/api/notices/stream` | — | SSE 实时通知 |
| POST | `/api/notices/{id}/read` | `notice:read` | 单条已读 |

消息落 MongoDB，未读数写 Redis；通知落 MySQL（`event_id + receiver_id` 幂等）后 SSE 推送。

---

## 7. 平台域 `/api/platform`

平台级接口不带 `X-Tenant-Id`，仅平台管理员可调用；超管是权限并集。

| 方法 | 路径 | 权限码 | 说明 |
| --- | --- | --- | --- |
| GET/POST | `/api/platform/admins` | `platform:admin` | 平台账号列表 / 新建 |
| PUT | `/api/platform/admins/{id}/status` | `platform:admin` | 启停（只停用不物理删） |
| GET/PUT | `/api/platform/roles/{id}/permissions` | `platform:role` | 角色权限配置 |
| GET/POST | `/api/platform/tenants` | `platform:tenant` | 租户列表 / 开通 |
| POST | `/api/platform/tenants/{id}/suspend` | `platform:tenant` | 停用租户 |
| GET/POST | `/api/platform/packages` | `platform:package` | 套餐管理 |
| GET | `/api/platform/orders` | `platform:order` | 订单列表 |
| POST | `/api/platform/refunds/{id}/review` | `platform:refund` | 退款初审（客服） |
| POST | `/api/platform/refunds/{id}/approve` | `platform:super` | 退款终审（超管，客服初审后才可调用） |
| GET | `/api/platform/audit-logs` | `platform:audit` | 平台审计导出 |

---

## 8. 统计与工作台 `/api/reports`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/reports/workbench` | 我的工作台（今日安排 / 待验收 / 逾期） |
| GET | `/api/reports/projects/{id}/overview` | 项目概览（进度 / 阶段） |
| GET | `/api/reports/projects/{id}/members` | 成员负载（周计划统计） |
| GET | `/api/reports/overdue` | 逾期任务清单（含自动关闭预警） |

---

## 9. 接口到业务模块的映射

编号规则沿用规划：**BR → F → P → M → API → AC**。新增需求至少打通一条链。

| 模块 | 核心接口 | 验收用例 |
| --- | --- | --- |
| M01 认证 | `/api/auth/login` | AC-01 |
| M02 RBAC | `/api/system/routes` `/api/platform/roles/{id}/permissions` | AC-09 / AC-12 |
| M05 团队席位 | `POST /api/teams/{id}/invitations` | AC-02 |
| M06 项目模板 | `POST /api/projects` / `POST /api/projects/apply` | AC-03 |
| M07–M08 阶段任务 | `POST /api/tasks/{id}/submit` `/verify` | AC-04 / AC-05 |
| M09 计划 | `POST /api/plans/daily/{id}/submit` | AC-06 |
| M11 通知 | `GET /api/notices/stream` | AC-07 |
| M04 审计 | `GET /api/platform/audit-logs` | AC-10 |
| M15 计费 | `POST /api/billing/orders` + 回调 | AC-11 |
| M10 消息 | `WS /api/chat/ws` | AC-13 |
| 本轮新增：审批 | `POST /api/approvals/{id}/approve` | 待补 |
| 本轮新增：工单 | `POST /api/support/tickets` `POST /api/support/grants` | 待补 |

---

## 10. 落地顺序建议

1. **先统一路径口径**：把规划里的 `/api/v1` 全部收敛到 `/api`，`/tasks/{id}/confirm` 改 `/verify`（保留兼容别名）。
2. **先契约后代码**：SpringDoc OpenAPI 生成契约 → 前端 mock → 并行开发。
3. **审批类接口优先做服务端执行**：三段式（申请/审批/执行）在一个本地事务，前端不得直接改状态。
4. **幂等先接入**：所有写接口带 `X-Idempotency-Key`，回调类用渠道流水唯一键兜底。
5. **权限码与数据范围双层校验**：每个写接口都要写 `@RequirePerm` + 项目负责人/任务负责人校验，失败写审计。
