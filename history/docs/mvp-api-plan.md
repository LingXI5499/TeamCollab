# TeamCollab 最小 MVP 接口方案（V1.2 已按最新口径更新）

- 版本：V1.2
- 日期：2026-12-02
- 状态：方案定稿，待开发
- 范围：平台端收敛、租户端菜单收敛、单套餐订单闭环、客服工单、操作/审计日志、成员管理
- 数据库原则：**不改表结构、不加字段、不加索引**；只允许一个幂等的数据收敛迁移（菜单、角色绑定、套餐状态）

---

## 1. 最终结论

### 1.1 平台端只保留

| 模块 | 能力 |
| --- | --- |
| 租户管理 | 增、改、查、启用、停用；**不可删除** |
| 订单管理 | 只有一个套餐；平台可查看/代下单/关闭待支付单；租户必须支付后开通 |
| 客服账号 | 超管专用；增、改、查、启用、停用、重置密码、逻辑删除 |
| 客服工单 | 超管与客服都可处理；租户 BOSS 与客服沟通 |
| 角色管理 | 只有「客服」一个可管理角色；超管为内置固定角色，不进入角色列表 |
| 权限管理 | 只维护平台域权限；增删改查、启用停用、逻辑删除 |
| 菜单管理 | 只维护平台菜单；增删改查、显示隐藏、逻辑删除 |
| 操作日志 | 只读查询、详情 |
| 审计日志 | 只读查询、详情 |

### 1.2 租户端菜单

| 身份 | 菜单 |
| --- | --- |
| BOSS（TENANT_OWNER） | 工作台、计划、通知、项目、任务、团队群聊、客服工单、成员管理、订单 |
| 普通成员（TENANT_MEMBER） | 工作台、计划、通知、项目、任务、团队群聊 |

### 1.3 不再出现在 MVP 的功能

平台套餐管理、退款、发票、优惠券、对账、催收、平台运营看板、租户自助申请、项目阶段与验收、项目模板管理、团队角色配置页、项目角色配置页、复杂工单 SLA/授权/满意度、成员角色分配、超管转让。

> RBAC 引擎保留，不删除权限/菜单/角色底层能力；只是把「可配置范围」收敛到平台 RBAC。租户与项目改为内置固定角色，不再开放角色配置页面。项目阶段、验收、任务提交/退回流程全部下线。

---

## 2. 角色与菜单矩阵

### 2.1 平台菜单（9 项）

| 排序 | 菜单 | 路由 | 绑定权限 | 超管 | 客服 |
| --- | --- | --- | --- | --- | --- |
| 20 | 租户管理 | `/platform/tenants` | `platform:tenant:list` | 是 | 可授权 |
| 30 | 订单管理 | `/platform/orders` | `platform:order:view` | 是 | 可授权 |
| 40 | 客服账号 | `/platform/support-accounts` | `platform:admin:view` | 是 | 否 |
| 50 | 客服工单 | `/platform/tickets` | `platform:ticket:view` | 是 | 是 |
| 60 | 角色管理 | `/platform/roles` | `platform:role:view` | 是 | 否 |
| 70 | 权限管理 | `/platform/permissions` | `platform:permission:view` | 是 | 否 |
| 80 | 菜单管理 | `/platform/menus` | `platform:menu:view` | 是 | 否 |
| 90 | 操作日志 | `/platform/operation-logs` | `platform:audit:view` | 是 | 否 |
| 100 | 审计日志 | `/platform/audit-logs` | `platform:audit:view` | 是 | 否 |

客服默认可见：租户管理、订单管理、客服工单。客服是否能看到租户/订单，由超管在「角色管理」中同时调整权限和菜单；工单菜单默认保留。

### 2.2 平台权限口径

超管固定拥有全部平台权限，不参与分配。

客服角色最多只能拥有以下权限：

- 租户：`platform:tenant:list/detail/create/update/suspend`
- 订单：`platform:order:view/manage`
- 工单：`platform:ticket:view/assign/close`

客服不能拥有：客服账号管理、角色/权限/菜单管理、日志查看、退款/财务/套餐维护等权限。后端在保存客服角色权限时做白名单校验，前端只展示可分配项。

### 2.3 租户角色

| 角色 | 说明 | 菜单 | 权限 |
| --- | --- | --- | --- |
| `TENANT_OWNER` | 开通租户的 BOSS，唯一 | 9 项 | 本租户全部业务权限；成员管理、邀请、订单支付、工单 |
| `TENANT_MEMBER` | 普通成员 | 6 项 | 工作台、项目/任务/计划/通知/群聊的日常协作权限 |

普通成员不显示、也不能调用：成员管理、邀请成员、订单、客服工单、团队角色、项目角色配置。

### 2.4 项目角色（内置，不开放配置）

- 项目创建人（BOSS）自动成为 `PROJECT_LEAD`，拥有该项目全部权限。
- 被 BOSS 分配任务的租户成员自动成为 `PROJECT_MEMBER`。
- BOSS 对本租户所有项目拥有兜底管理权，可查看所有项目和所有任务。
- 普通成员只看自己参与的项目、只看分配给自己的任务。
- 删除 `/projects/:id/roles` 页面与项目列表、任务看板上的「角色权限」入口；项目角色表保留，阶段表保留但不再写入/展示。

---

## 3. 核心业务规则

### 3.1 租户状态与「必须充值」

租户状态使用现有字段：

- `tenant.status`：`PENDING` / `ACTIVE` / `SUSPENDED`
- `tenant.billing_status`：`TRIAL`（未付费）/ `ACTIVE` / `SUSPENDED`
- 是否真正可用，以 `tenant_subscription` 是否存在 `ACTIVE` 且 `period_end >= 今天` 为准。

规则：

1. 平台开通租户后为 `PENDING`，不自动赠送试用。
2. BOSS 可登录，但只能访问：个人中心、订单/套餐、支付、退出登录。
3. 普通成员在租户未开通时登录，只能看到「待 BOSS 充值」提示页，不能进入工作台。
4. BOSS 完成支付后：订单 `EFFECTIVE`，生成/续期 `tenant_subscription`，租户变为 `ACTIVE`，菜单和业务接口解锁。
5. 平台停用租户：`status=SUSPENDED`，所有租户成员立即不能调用业务接口；BOSS 也不能新建订单，只能查看提示。
6. 订阅到期：不依赖定时任务，接口按 `period_end` 实时判断；到期后回到「待充值」状态。

### 3.2 单套餐

MVP 不做生产级套餐体系，只保留一个最简单的「全能版」套餐，直接复用现有 `TEAM` 套餐编码：

- 名称：全能版
- 价格：¥200 / 30 天
- 席位：固定 20 人
- 权限：租户内全部业务权限开放
- 项目数、存储、API、自定义角色等配额：全部不做限制，也不做校验
- 无年付、无超席加价、无套餐档位、无免费试用

`STARTER`、`BUSINESS`、`ENTERPRISE` 下架；演示租户改为 `TEAM` + 20 席。平台端不提供套餐管理页面，套餐由种子/迁移固定。

> 如果后续要改成「一次支付永久使用」，只需把服务期从 30 天改成长期，接口不变。

### 3.3 订单状态机

```text
CREATED -> PENDING -> PAID -> EFFECTIVE
CREATED/PENDING -> CLOSED
```

- 平台或 BOSS 创建订单后为 `PENDING`。
- BOSS 支付（MVP 使用模拟支付）后：`PAID`，随后授予权益并变为 `EFFECTIVE`。
- 只有 `CREATED/PENDING` 可关闭；已支付/已生效不可关闭。
- 平台不能代替租户标记已支付；必须由 BOSS 在租户端完成支付。
- 每笔订单固定 ¥200、20 席、30 天；新购创建 `NEW`，已有有效订阅创建 `RENEW`，不做扩席订单。

### 3.4 工单状态机

```text
OPEN -> PROCESSING -> RESOLVED -> CLOSED
OPEN/PROCESSING -> CLOSED
```

- 租户 BOSS 创建工单，平台客服/超管接单、回复、解决、关闭。
- BOSS 可补充回复、关闭自己的工单。
- 工单关闭即归档，**不物理删除、不逻辑删除**，保留沟通记录。
- 不做附件、SLA、满意度、内部备注、只读授权。

### 3.5 成员管理

- 只有 BOSS 可以查看成员菜单和调用成员接口。
- 邀请成员生成邀请链接，被邀请人设置密码后成为 `TENANT_MEMBER`。
- BOSS 可编辑成员姓名、手机号、部门；可停用/启用；可移除。
- BOSS 自己不可被停用、移除；OWNER 唯一。
- 邀请占用席位；取消/过期释放；达到 20 席上限时拒绝邀请。
- 不提供成员角色修改接口；团队成员身份固定为 BOSS 或 MEMBER。

### 3.6 群聊范围

- 团队群聊必须保留并可用，BOSS 和普通成员都能进入。
- MVP 只做群聊：现有项目群、话题群、消息发送、历史消息、撤回、已读游标、WebSocket 推送全部保留。
- 不做私信 / 单聊：不新增私信入口、私信接口、私信会话类型，也不在群聊页放「私聊」按钮。
- 当前 `chat_channel` 表要求频道属于项目，因此「团队群聊」继续按项目群 / 话题群呈现，不额外做租户级大群，避免改表。

### 3.7 项目与任务

- 一个租户（团队）可以同时有多个项目；一个项目有多条任务。
- **阶段直接砍掉**：不创建 `project_phase`，任务 `phase_id` 一律为空，前端不出现阶段、阶段验收、阶段复盘入口。
- **任务只由 BOSS 创建**：BOSS 在任务管理页创建任务，选择所属项目、负责人、标题、描述、优先级、截止日期。
- **任务只由 BOSS 分配/改派/编辑/删除**：BOSS 可以增删改查所有任务，可以把任务分配给本租户任意有效成员；如果该成员还不是项目成员，后端自动补成 `PROJECT_MEMBER`。
- **普通成员只能看自己的任务**：列表、详情、看板都只返回 `assignee_id = 当前成员` 的任务；不能看到同项目其他人的任务。
- **普通成员只能改完成状态**：只允许把任务状态改成 `TODO` / `DOING` / `DONE`，不能改标题、描述、负责人、截止日期，不能创建或删除任务。
- **任务状态简化**：MVP 只使用 `TODO`（待开始）、`DOING`（进行中）、`DONE`（已完成）三个状态；提交、验收、退回、阻塞、 reopen 流程全部不展示。
- **BOSS 看板**：BOSS 工作台/看板显示本租户所有项目、所有成员的任务完成情况，可按项目、成员、状态筛选。
- **成员看板**：普通成员工作台只显示自己的任务数量和完成情况。

---

## 4. API 统一约定

- Base URL：`/api`
- 认证：`Authorization: Bearer <token>`
- 成功：直接返回资源；分页统一 `{ page, size, total, items }`
- 失败：HTTP 状态码 + `{ code, message, traceId?, data? }`
- 分页参数：`page` 从 1 开始，`size` 最大 100
- 时间：`yyyy-MM-dd HH:mm:ss`
- ID：统一字符串返回，前端不做数值运算
- 权限：后端 `@RequirePerm` / OWNER 校验；前端只做展示控制，不作为安全边界
- 关键业务错误码：
  - `TENANT_NOT_ACTIVE`：租户未充值/已到期/被停用
  - `SEAT_LIMIT_EXCEEDED`：席位不足
  - `ORDER_STATUS_INVALID`：订单状态不允许当前操作
  - `TICKET_STATUS_INVALID`：工单状态不允许当前操作
  - `OWNER_PROTECTED`：不能操作 BOSS 自己
  - `PERMISSION_IN_USE`：权限被角色/菜单引用，不能删除
  - `MENU_HAS_CHILDREN`：菜单存在子菜单，不能删除

---

## 5. 完整接口清单

### 5.1 登录与当前上下文

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/sessions` | 公开 | 登录，保留现有 `account/password/loginType/principalType` |
| DELETE | `/api/sessions/current` | 登录 | 退出 |
| GET | `/api/users/me` | 登录 | 当前用户、租户摘要、`tenantAccess` |
| GET | `/api/users/me/menus` | 登录 | 按角色 + 租户可用状态返回菜单树 |
| GET | `/api/users/me/permissions` | 登录 | 当前权限集合，供按钮显示 |
| PUT | `/api/users/me/password` | 登录 | 修改密码 |
| GET | `/api/invitations/{token}` | 公开 | 邀请预览：租户名、邮箱、身份、过期时间 |
| POST | `/api/invitations/{token}/accept` | 公开 | 接受邀请并设置密码；OWNER 邀请接受后成为 BOSS |

`GET /api/users/me` 增加：

```json
{
  "tenantAccess": {
    "canUse": false,
    "reason": "TENANT_NOT_ACTIVE",
    "tenantStatus": "PENDING",
    "billingStatus": "TRIAL",
    "subscriptionEnd": null,
    "pendingOrderNo": "ORD-..."
  }
}
```

### 5.2 平台租户管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/tenants` | `platform:tenant:list` | 分页，`keyword/status/billingStatus` |
| GET | `/api/platform/tenants/{id}` | `platform:tenant:detail` | 详情，含订阅、席位、待支付订单 |
| POST | `/api/platform/tenants` | `platform:tenant:create` | 开通租户 + 生成 BOSS 激活邀请 |
| PUT | `/api/platform/tenants/{id}` | `platform:tenant:update` | 改名称、行业、规模、所有者信息 |
| PUT | `/api/platform/tenants/{id}/status` | `platform:tenant:suspend` | 启用/停用，`ACTIVE` 或 `SUSPENDED` |
| POST | `/api/platform/tenants/{id}/owner-invitation` | `platform:tenant:update` | 重发 BOSS 激活邀请 |

创建租户请求：

```json
{
  "tenantName": "星舟科技",
  "industry": "互联网/软件",
  "companySize": "11-20",
  "ownerName": "林知远",
  "ownerEmail": "lin.zhiyuan@xingzhou.com"
}
```

创建响应：

```json
{
  "tenant": { "id": "...", "tenantCode": "TENANT-...", "status": "PENDING" },
  "ownerInviteUrl": "http://.../invite/...",
  "inviteExpireTime": "2026-12-09 12:00:00"
}
```

规则：

- 不接收 `planCode`、`seatLimit`；服务端固定 `TEAM`、20 席。
- 不提供 `DELETE /api/platform/tenants/{id}`。
- 停用不等于删除；历史订单、成员、工单保留。

### 5.3 平台客服账号管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/support-accounts` | `platform:admin:view` | 分页，只返回客服角色账号 |
| GET | `/api/platform/support-accounts/{id}` | `platform:admin:view` | 详情 |
| POST | `/api/platform/support-accounts` | `platform:admin:manage` | 新建客服，角色固定 `PLATFORM_SUPPORT` |
| PUT | `/api/platform/support-accounts/{id}` | `platform:admin:manage` | 改姓名、邮箱、手机号 |
| PUT | `/api/platform/support-accounts/{id}/status` | `platform:admin:manage` | 启用/停用 |
| PUT | `/api/platform/support-accounts/{id}/password` | `platform:admin:manage` | 重置密码 |
| DELETE | `/api/platform/support-accounts/{id}` | `platform:admin:manage` | 逻辑删除；不能删除超管 |

不提供：角色分配、转让超管、把客服提升为超管。

### 5.4 平台角色管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/roles` | `platform:role:view` | 只返回「客服」角色；超管不进入列表 |
| GET | `/api/platform/roles/{id}` | `platform:role:view` | 角色详情，含已分配权限码与菜单 ID |
| PUT | `/api/platform/roles/{id}/permissions` | `platform:role:manage` | 保存客服权限，白名单校验 |
| PUT | `/api/platform/roles/{id}/menus` | `platform:role:manage` | 保存客服菜单，只允许租户/订单/工单 |

不提供：`POST /roles`、`PUT /roles/{id}`、`DELETE /roles/{id}`。

### 5.5 平台权限管理

只维护 `scope=PLATFORM`，租户/项目权限作为系统内置数据保留，不在本页展示。

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/permissions` | `platform:permission:view` | 分页，`keyword/status`，默认只查启用 |
| GET | `/api/platform/permissions/{id}` | `platform:permission:view` | 详情 |
| POST | `/api/platform/permissions` | `platform:permission:manage` | 新增平台权限 |
| PUT | `/api/platform/permissions/{id}` | `platform:permission:manage` | 改名称、类型、分组、备注；权限码不可改 |
| PUT | `/api/platform/permissions/{id}/status` | `platform:permission:manage` | 启用/停用；被菜单引用时禁止停用 |
| DELETE | `/api/platform/permissions/{id}` | `platform:permission:manage` | 逻辑删除；被角色/菜单引用返回 409 |

新增请求：

```json
{
  "permCode": "platform:tenant:view",
  "permName": "租户查看",
  "permType": "API",
  "permGroup": "tenant",
  "remark": ""
}
```

### 5.6 平台菜单管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/menus` | `platform:menu:view` | 树形返回 |
| GET | `/api/platform/menus/{id}` | `platform:menu:view` | 详情 |
| POST | `/api/platform/menus` | `platform:menu:manage` | 新增菜单 |
| PUT | `/api/platform/menus/{id}` | `platform:menu:manage` | 编辑；菜单编码不可改 |
| PUT | `/api/platform/menus/{id}/status` | `platform:menu:manage` | 显示/隐藏 |
| DELETE | `/api/platform/menus/{id}` | `platform:menu:manage` | 逻辑删除；有子菜单 409；先解除角色绑定 |

`routePath` 必须在前端路由白名单内，禁止外链和 `javascript:`。

### 5.7 平台日志

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/logs` | `platform:audit:view` | `logType=OPERATION/AUDIT`，分页筛选 |
| GET | `/api/platform/logs/{id}` | `platform:audit:view` | 详情，含 before/after JSON |

查询参数：

`logType, actorType, actorId, action, objectType, result, tenantId, startTime, endTime, page, size`

说明：

- 操作日志：租户、客服账号、角色、权限、菜单、订单、工单等写操作，`log_type=OPERATION`。
- 审计日志：权限变更、租户停用、订单支付/关闭、成员移除等敏感动作，`log_type=AUDIT`。
- 日志只读；**不提供编辑、启用停用、逻辑删除**，避免审计记录被篡改。
- 如果必须支持“逻辑删除日志”，只允许超管软删，并且删除动作本身再写一条审计日志；默认不做。

### 5.8 平台订单管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/orders` | `platform:order:view` | 分页，`tenantId/status/orderType/keyword` |
| GET | `/api/platform/orders/{id}` | `platform:order:view` | 详情 |
| POST | `/api/platform/orders` | `platform:order:manage` | 代租户创建待支付订单 |
| POST | `/api/platform/orders/{id}/close` | `platform:order:manage` | 关闭待支付订单 |

代下单请求：

```json
{
  "tenantId": "1"
}
```

规则：

- 服务端固定 `planCode=TEAM`、¥200、20 席、30 天。
- 无有效订阅 -> `NEW`；有有效订阅 -> `RENEW`。
- 平台不能标记已支付，不能退款，不能改价。
- 不提供 `/api/platform/plans` 页面与套餐维护入口。

### 5.9 平台工单管理

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/platform/support/tickets` | `platform:ticket:view` | 分页，`tenantId/status/priority/assigneeId/keyword` |
| GET | `/api/platform/support/tickets/{id}` | `platform:ticket:view` | 详情 + 回复列表 |
| PUT | `/api/platform/support/tickets/{id}` | `platform:ticket:view` | 改优先级/状态 |
| POST | `/api/platform/support/tickets/{id}/assign` | `platform:ticket:assign` | 指派客服 |
| POST | `/api/platform/support/tickets/{id}/replies` | `platform:ticket:view` | 客服回复 |
| POST | `/api/platform/support/tickets/{id}/resolve` | `platform:ticket:close` | 标记已解决 |
| POST | `/api/platform/support/tickets/{id}/close` | `platform:ticket:close` | 关闭 |

不提供物理删除；关闭即归档。

### 5.10 租户成员管理（仅 BOSS）

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/teams/{tenantId}/members` | BOSS | 分页/筛选成员 |
| GET | `/api/teams/{tenantId}/members/{memberId}` | BOSS | 成员详情 |
| PUT | `/api/teams/{tenantId}/members/{memberId}` | BOSS | 改姓名、手机号、部门 |
| PUT | `/api/teams/{tenantId}/members/{memberId}/status` | BOSS | 启用/停用；不能操作 OWNER |
| DELETE | `/api/teams/{tenantId}/members/{memberId}` | BOSS | 逻辑移除；不能操作 OWNER |
| POST | `/api/teams/{tenantId}/invitations` | BOSS | 邀请成员 |
| GET | `/api/teams/{tenantId}/invitations` | BOSS | 待接受/已过期邀请 |
| POST | `/api/invitations/{token}/resend` | BOSS | 重发邀请 |
| DELETE | `/api/teams/{tenantId}/invitations/{invitationId}` | BOSS | 取消邀请，释放席位 |

不提供 `PUT /members/{id}/role`；成员身份固定。

### 5.11 租户订单与支付

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/billing/access` | 登录 | 当前租户是否可用、原因、待支付订单 |
| GET | `/api/billing/plans` | `team:billing:view` | 只返回 TEAM 一个套餐 |
| GET | `/api/billing/subscription` | `team:billing:view` | 当前订阅 |
| GET | `/api/billing/orders` | `team:billing:view` | 本租户订单分页 |
| GET | `/api/billing/orders/{orderNo}` | `team:billing:view` | 订单详情 |
| POST | `/api/billing/orders` | `team:billing:pay` | BOSS 创建新购/续费订单 |
| POST | `/api/billing/orders/{orderNo}/pay` | `team:billing:pay` | MVP 模拟支付，渠道 `MOCK` |
| POST | `/api/billing/orders/{orderNo}/close` | `team:billing:pay` | BOSS 关闭待支付订单 |

创建订单请求：

```json
{
  "idempotencyKey": "tenant-1-20261202-01"
}
```

服务端固定：TEAM、¥200、20 席、30 天。前端不传套餐、金额、席位数、周期。

支付请求：

```json
{ "channel": "MOCK" }
```

支付成功后服务端必须完成：

1. 订单 `PAID -> EFFECTIVE`；
2. 生成/续期 `tenant_subscription`；
3. 更新 `tenant.plan_code=TEAM`、`seat_limit=20`、`status=ACTIVE`、`billing_status=ACTIVE`、服务期；
4. 写操作日志 + 审计日志；
5. 发送站内通知（复用 outbox，不新增表）。

### 5.12 租户工单（仅 BOSS）

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/support/tickets` | BOSS | 创建工单 |
| GET | `/api/support/tickets` | BOSS | 本租户工单分页 |
| GET | `/api/support/tickets/{id}` | BOSS | 详情 + 回复 |
| PUT | `/api/support/tickets/{id}` | BOSS | 仅 OPEN 可改标题/分类/内容/优先级 |
| POST | `/api/support/tickets/{id}/replies` | BOSS | 追加回复 |
| POST | `/api/support/tickets/{id}/close` | BOSS | 关闭自己的工单 |

普通成员没有工单菜单，也没有 `team:support:ticket:*` 权限。

### 5.13 项目与任务

#### 项目

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/projects` | 登录 | BOSS 看本租户全部；成员只看自己参与的项目 |
| GET | `/api/projects/{id}` | 项目可见 | 项目基本信息 + 任务统计；不返回阶段 |
| POST | `/api/projects` | BOSS | 创建项目；不生成阶段、不套模板 |
| PUT | `/api/projects/{id}` | BOSS | 编辑名称、目标、说明、起止日期 |
| PUT | `/api/projects/{id}/status` | BOSS | `ACTIVE` / `ARCHIVED`；不做物理删除 |
| GET | `/api/projects/{id}/members` | 项目可见 | 项目成员展示；不提供角色调整 |

项目创建请求：

```json
{
  "projectName": "校园二手交易平台",
  "goal": "让校园闲置物品在 3 天内完成撮合",
  "description": "可选说明",
  "startDate": "2026-12-02",
  "endDate": "2026-12-31"
}
```

**阶段接口全部下线**：`/api/projects/{id}/phases/**`、阶段验收、阶段复盘不进入前端，不生成阶段数据；任务 `phase_id` 保持为空。

#### 任务

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/tasks` | BOSS | 全部任务分页，`projectId/assigneeId/status/keyword` |
| GET | `/api/tasks/{id}` | BOSS；成员仅本人任务 | 任务详情 |
| POST | `/api/tasks` | BOSS | 创建并分配任务 |
| PUT | `/api/tasks/{id}` | BOSS | 编辑标题、描述、优先级、截止日、负责人 |
| PUT | `/api/tasks/{id}/assignee` | BOSS | 单独改派负责人 |
| DELETE | `/api/tasks/{id}` | BOSS | 逻辑删除任务 |
| PUT | `/api/tasks/{id}/status` | BOSS；成员仅本人任务 | 只改 `TODO/DOING/DONE` |
| GET | `/api/users/me/tasks` | 登录 | 当前成员自己的任务；成员唯一任务列表入口 |
| GET | `/api/projects/{projectId}/tasks` | BOSS；成员仅本人 | 项目内任务；成员过滤为 assignee=本人 |

任务创建/编辑请求：

```json
{
  "projectId": "1",
  "taskTitle": "完成登录页改版",
  "taskDesc": "可选",
  "assigneeId": "12",
  "priority": "NORMAL",
  "dueDate": "2026-12-10"
}
```

任务状态请求：

```json
{ "status": "DOING" }
```

规则：

- 任务负责人必须是本租户有效成员；不是项目成员时，后端自动补为 `PROJECT_MEMBER`。
- 普通成员不能调用 `GET /api/tasks`、`POST /api/tasks`、`PUT /api/tasks/{id}`、`DELETE /api/tasks/{id}`、`PUT /api/tasks/{id}/assignee`。
- 普通成员只能读取 `assignee_id = 当前成员` 的任务，只能改该任务状态。
- 不再使用 `SUBMITTED/REJECTED/REOPENED/BLOCKED` 流程；后端如遇历史状态，统一映射为 `TODO/DOING/DONE` 展示。
- 任务删除为逻辑删除，不物理删除。

#### 看板

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/reports/workbench` | 登录 | 角色自适应：BOSS 看全租户，成员只看自己 |
| GET | `/api/reports/boss-board` | BOSS | 全部项目/成员/状态的任务统计与完成率 |
| GET | `/api/reports/projects/{id}/overview` | 项目可见 | 项目任务状态统计；不再返回阶段进度 |

BOSS 看板按 `项目 × 成员 × 状态` 展示，至少包含：总任务数、TODO/DOING/DONE 数量、完成率、逾期数。成员工作台只显示自己的同口径数据。

### 5.14 其他复用接口

- 计划：`/api/plans/**`
- 通知：`/api/notifications/**`
- 群聊：`/api/projects/{projectId}/channels/**`、`/api/channels/**`，保留项目群/话题群、消息、撤回、已读、WebSocket 推送
- 私信：MVP 不实现，不新增 `/api/direct-messages` 或单聊频道；前端不出现私信入口

项目角色配置接口（`/api/projects/{projectId}/rbac/**`）和团队角色配置接口（`/api/tenant/roles/**`）从路由与导航下线，后端保留代码但不再暴露入口。

### 5.15 关键返回结构

| VO | 关键字段 |
| --- | --- |
| `PlatformTenantVO` | `id, tenantCode, tenantName, industry, companySize, planCode, planName, seatLimit, seatUsed, ownerName, ownerEmail, status, billingStatus, lifecycleStage, subscriptionStatus, periodStart, periodEnd, pendingOrderNo, createTime, updateTime` |
| `PlatformSupportAccountVO` | `id, username, realName, email, phone, status, lastLoginAt, createTime` |
| `PlatformRoleVO` | `id, roleCode, roleName, status, remark, permissionCodes, menuIds` |
| `PermissionVO` | `id, permCode, permName, scope, permType, permGroup, status, remark, createTime` |
| `PlatformMenuVO` | `id, menuCode, parentId, menuName, routePath, permCode, sortNo, visible, children` |
| `OperationLogVO` | `id, logType, tenantId, tenantName, actorType, actorId, actorName, action, objectType, objectId, result, ip, traceId, remark, beforeJson, afterJson, createTime` |
| `OrderVO` | `id, orderNo, tenantId, tenantName, orderType, planCode, planName, billingMonths, seatCount, amount, payableAmount, status, grantStatus, paidTime, periodStart, periodEnd, createTime` |
| `TicketVO` | `id, ticketNo, tenantId, tenantName, category, title, content, priority, status, submitterId, submitterName, assigneeId, assigneeName, replies, createTime, updateTime` |
| `TeamMemberVO` | `id, userId, userName, email, phone, dept, teamRole, seatStatus, joinedAt, lastActive` |
| `InvitationVO` | `id, email, userName, teamRole, inviteUrl, status, expireTime` |
| `ProjectVO` | `id, projectCode, projectName, goal, description, ownerMemberId, startDate, endDate, status, taskTotal, taskDone, createTime` |
| `TaskVO` | `id, taskNo, projectId, projectName, taskTitle, taskDesc, assigneeId, assigneeName, creatorId, priority, status, dueDate, completedAt, createTime` |
| `BossBoardVO` | `total, todo, doing, done, completionRate, overdue, byProject[], byMember[]` |

---

## 6. 前端路由与页面

### 6.1 平台

| 路由 | 页面 |
| --- | --- |
| `/platform/tenants` | `PlatformTenantList.vue` |
| `/platform/orders` | `PlatformOrderList.vue` |
| `/platform/support-accounts` | `PlatformSupportAccountList.vue`（由 `PlatformAdminList.vue` 收敛） |
| `/platform/tickets` | `PlatformTicketWorkbench.vue` |
| `/platform/roles` | `PlatformRoleList.vue` |
| `/platform/permissions` | `PermissionCatalog.vue` |
| `/platform/menus` | `PlatformMenuTree.vue` |
| `/platform/operation-logs` | `PlatformOperationLog.vue` |
| `/platform/audit-logs` | `PlatformAuditLog.vue` |

### 6.2 租户

| 路由 | 页面 | 可见身份 |
| --- | --- | --- |
| `/workbench` | `WorkbenchHome.vue` | BOSS 看全租户任务看板；成员只看自己的任务统计 |
| `/plans` | `PlanWeek.vue` | BOSS/成员 |
| `/notices` | `NoticeCenter.vue` | BOSS/成员 |
| `/projects` | `ProjectList.vue` | BOSS 看全部项目；成员只看自己参与的项目 |
| `/projects/:id` | `ProjectDetail.vue` | 项目可见成员；只展示项目信息和任务，不展示阶段 |
| `/tasks` | `TaskCenter.vue` | BOSS 任务管理（全部任务增删改查/分配）；成员我的任务（只读+改状态） |
| `/chat` | `ChatRoom.vue` | BOSS/成员 |
| `/team/members` | `TeamMemberList.vue` | 仅 BOSS |
| `/support` | `SupportHome.vue` | 仅 BOSS |
| `/billing/orders` | `TeamOrderList.vue` | 仅 BOSS |
| `/tenant-inactive` | `TenantInactive.vue` | 未充值成员提示页，不进入菜单 |

BOSS 与成员共用 `/tasks` 路由，页面内按角色切换：
- BOSS：任务列表 + 新建/编辑/删除/分配 + 状态筛选 + 看板入口。
- 成员：只显示「我的任务」，只提供状态切换按钮。

### 6.3 删除入口

- `/team/roles`、`TeamAccessControl.vue`：从路由和侧栏移除
- `/projects/:id/roles`、`ProjectRoleConfig.vue`：从路由和项目入口移除
- 项目创建向导中的阶段步骤、项目详情里的阶段/验收/复盘 tab、任务提交/验收/退回按钮：全部移除
- 项目列表、任务看板上的「角色权限」按钮移除
- 平台 `/platform/admins` 改为 `/platform/support-accounts`，页面只展示客服
- 平台订单页去掉退款、发票、优惠券入口
- 租户订单页去掉「平台确认支付」，改成 BOSS 自己「立即支付」
- 公共注册页只保留邀请接受场景，不再开放租户自助注册/申请

---

## 7. 后端改造清单

### 7.1 新增/调整

1. `TenantAccessService`：计算 `canUse`、原因、订阅到期；提供 `GET /api/billing/access`。
2. `TenantAccessInterceptor`：租户业务接口统一拦截未充值/停用租户；放行登录、个人中心、账单/订单、支付、退出。
3. 平台租户：新增更新、启用停用、BOSS 激活邀请重发；创建租户时创建 `sys_user` + `tenant_invite`（`source=PLATFORM`、`team_role=OWNER`）。
4. 平台客服账号：`PlatformAdminService` 增加按客服角色过滤、重置密码、逻辑删除；移除角色分配与超管转让入口。
5. 平台角色：`RbacManageService` 增加客服权限白名单校验；平台角色只允许编辑客服；删除角色创建/删除接口。
6. 权限：平台权限列表固定 `scope=PLATFORM`；增加状态切换；删除前校验角色/菜单引用。
7. 菜单：平台菜单增加状态切换；删除前检查子菜单、解除角色绑定；路由白名单校验。
8. 日志：新增平台日志分页/详情查询；业务写操作补 `OPERATION` / `AUDIT` 记录；日志只读。
9. 订单：`PlanService` 只返回 TEAM；`OrderService` 固定套餐、支持平台代下单；新增模拟支付 `pay(orderNo, MOCK)`；支付后更新租户/订阅。
10. 工单：补齐租户 BOSS 编辑/关闭、平台列表/详情/更新/指派/回复/解决/关闭；状态机校验。
11. 成员：补齐成员详情、编辑、启用停用、邀请列表/取消；移除角色修改；OWNER 保护；席位校验。
12. 项目：创建项目不再生成阶段；项目列表按 BOSS/成员做数据范围过滤；项目详情只返回任务统计；阶段接口/页面下线。
13. 任务：新增 BOSS 任务分页、创建、编辑、删除、改派；新增成员状态更新；成员列表/详情/看板强制 `assignee_id=当前成员`；任务状态收敛为 `TODO/DOING/DONE`。
14. 看板：`workbench` 按角色返回；新增 BOSS 全租户任务看板；项目 overview 改为任务状态统计，不再依赖阶段。
15. 项目角色：移除项目角色配置 Controller 路由/权限入口；项目创建时自动分配 LEAD；分配任务时自动补 MEMBER。
16. 审计：所有新增写接口统一写 `operation_log`，变更前后 JSON 脱敏。

### 7.2 明确不做的后端能力

- 租户删除、注销、数据交付
- 退款、发票、优惠券、对账、催收
- 多套餐、套餐新增/改价
- 平台看板/财务毛利
- 工单 SLA、内部备注、只读授权、满意度
- 项目阶段、阶段验收、阶段复盘、任务提交/验收/退回流程
- 租户/项目自定义角色、菜单配置
- 平台超管转让

---

## 8. 数据库与数据收敛

### 8.1 表结构

**0 张表新增、0 个字段新增、0 个索引新增。**

现有表足够：

- `tenant` / `tenant_subscription` / `subscription_order`：租户与订单
- `platform_admin` / `platform_role` / `platform_role_permission` / `platform_role_menu`：平台账号与 RBAC
- `permission` / `platform_menu`：权限与菜单
- `tenant_member` / `tenant_invite` / `tenant_role` / `tenant_role_permission` / `tenant_role_menu` / `tenant_menu`：租户成员与 RBAC
- `support_ticket` / `support_ticket_reply`：工单
- `operation_log`：操作日志 + 审计日志（按 `log_type` 区分）
- `outbox_event` / `notification`：支付成功通知

### 8.2 数据收敛迁移

建议增加一个幂等迁移：`database/migration/20261205-mvp-convergence.sql`，只改数据，不改结构：

1. `package_plan`：只上架 `TEAM`；其余三个 `status=0`；`TEAM.monthly_price=200`、`seat_limit=20`、`seat_price=0`、`year_discount=1.0`、`project_limit=-1`、`custom_role_limit=-1`、`trial_days=0`；`feature_json` 全部开放；不校验存储/API/自定义角色配额。
2. 演示租户：`TENANT-001` 改为 `TEAM` + 20 席，订阅快照同步。
3. 平台菜单：保留 9 项；`platform:admins` 改名「客服账号」，路由改 `/platform/support-accounts`；新增操作日志、审计日志两个菜单。
4. 平台角色：客服只保留租户/订单/工单权限；客服菜单只绑定 3 项；超管绑定 9 项。
5. 平台权限：非 MVP 平台权限 `status=0`（保留记录，不物理删除）。
6. 租户菜单：`team:roles` 设为不可见并解除角色绑定；BOSS 9 项、成员 6 项。
7. 租户角色权限：成员移除 `team:member:view`、`team:support:ticket:*`；BOSS 保留全量。
8. 同步更新 `03-seed.sql` 与 `02-verify.sql` 的期望值。
9. 项目阶段：不再生成新阶段；历史 `project_phase` 数据保留但前端不展示，任务 `phase_id` 允许为空。

> 如果要求「连数据也不动」，替代方案是后端用 MVP 白名单过滤菜单和套餐、前端隐藏路由；但数据库里仍保留旧菜单/旧套餐/旧角色绑定，后续容易误配。建议做这次仅数据的收敛迁移。

---

## 9. 验收清单

### 平台端

- [ ] 超管登录看到 9 个菜单；客服登录最多看到租户、订单、工单 3 个。
- [ ] 超管可开通租户，生成 BOSS 激活链接；可编辑、启用、停用；没有删除入口。
- [ ] 客服账号可新增、编辑、启停、重置密码、逻辑删除；不能创建超管、不能转让超管。
- [ ] 角色页只有客服一个角色；可改权限/菜单；客服不能获得 RBAC/账号/日志权限。
- [ ] 权限可增删改查、启停；被引用删除返回 409；菜单可增删改查、显示隐藏；有子菜单删除返回 409。
- [ ] 操作日志/审计日志可筛选、看详情；没有编辑/删除按钮。
- [ ] 平台订单可查看、代下单、关闭待支付；不能标记已支付；套餐只有 TEAM。
- [ ] 平台工单可查看、指派、回复、解决、关闭；超管与客服都能处理。

### 租户端

- [ ] 新租户 BOSS 首次登录只能看到订单/支付；普通成员看到待充值提示，不能进工作台。
- [ ] BOSS 创建订单 -> 模拟支付 -> 租户激活 -> 菜单变为 9 项；成员菜单变为 6 项。
- [ ] 订单页只显示 TEAM 一个套餐；金额固定 ¥200、席位 20、服务期 30 天。
- [ ] BOSS 成员页可查、邀请、编辑、启停、移除；OWNER 不可被操作；满 20 席拒绝邀请。
- [ ] BOSS 可提交工单、查看回复、关闭；平台客服回复后 BOSS 能看到；普通成员无工单菜单。
- [ ] 团队群聊可用：BOSS 和普通成员都能进入同一个项目群/话题群，发消息、收消息、看历史、撤回、已读正常；页面没有私信入口。
- [ ] 一个租户可创建多个项目；项目创建、详情、任务页都没有阶段、验收、复盘入口。
- [ ] BOSS 可创建/编辑/删除任务，可把任务分配给本租户成员；成员不是项目成员时能自动加入项目。
- [ ] BOSS 任务页能看到全部项目、全部成员的任务；工作台/看板能按项目、成员、状态看完成率和逾期数。
- [ ] 普通成员任务页只看到自己的任务，不能看到同项目其他人的任务；只能改 `TODO/DOING/DONE`，没有新建/编辑/删除/改派按钮。
- [ ] 项目/任务/计划/通知/群聊原有功能可用；项目角色配置、团队角色配置、阶段配置入口不存在。
- [ ] 未充值/停用/过期租户调用业务接口返回 `TENANT_NOT_ACTIVE`，前端正确跳转。

### 工程

- [ ] 后端 `mvn -q -DskipTests compile` 通过。
- [ ] 前端 `npm run build` 通过。
- [ ] `02-verify.sql` 本地/Docker 全部 PASS。
- [ ] Docker 五容器健康；CI 在功能分支与 main 通过。

---

## 10. 开发顺序

1. 按已确认口径定稿，不再扩大范围。
2. 写数据收敛迁移、更新 seed/verify。
3. 后端：租户开通/激活 + 访问门槛 + 单套餐订单支付。
4. 后端：平台客服账号、客服角色白名单、权限/菜单状态、日志查询。
5. 后端：工单 CRUD、成员管理 CRUD、项目/任务 CRUD 与数据范围、项目角色入口下线、阶段下线；群聊接口保持并回归。
6. 前端：平台 9 页 + 租户 9/6 菜单 + 未激活页；项目/任务角色区分；群聊页保留，不加私信。
7. 联调：超管/客服/BOSS/成员四身份逐页验收。
8. 构建、Docker 重建、Git 提交、PR、CI。

---

## 11. 已确认口径

1. **单套餐**：¥200 / 30 天，固定 20 席，租户内全部业务权限开放；不做年付、超席、套餐档位、配额限制。
2. **日志**：操作日志/审计日志只读，不提供编辑、启停、逻辑删除。
3. **工单**：普通成员不能发工单，只有 BOSS 可以；平台超管和客服都能处理。
4. **群聊**：必须实现并保留；只做群聊，不做私信/单聊。
5. **项目/任务**：一个租户多个项目；阶段砍掉；任务只由 BOSS 创建、分配、增删改查；普通成员只看自己的任务并只改完成状态；BOSS 有全租户任务看板。
6. **数据库**：不改表结构；只做一次菜单/角色/套餐的数据收敛迁移。

如无其他修改，下一步直接按第 10 节开始开发。
