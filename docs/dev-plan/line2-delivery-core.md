# 线 2 · 交付主线：开发任务与验收清单

> 负责人：开发 B ｜ 后端独占模块（三层各一处）：`tenant` `project` `taskmodule` `plan` `comment` `stats`
> 即 `controller/{模块}/`、`service/{模块}/`（含 `impl`）、`mapper/{模块}/`、`resources/mapper/{模块}/`
> 前端独占目录：`frontend/src/views/{team,project,task,plan,workbench}`
> 依据：`docs/api-design.md` §4/§5/§9，`database/01-schema.sql` 模块 C（23 张表）

## 0. 开工前置

- [ ] 阶段 0A 后端公共就位（见线 1 文档第 0 节）
- [ ] 阶段 0B 前端公共就位（axios / 路由守卫 / 权限指令 / 布局 / store，同样见线 1 第 0 节）
- [ ] 线 1 的 `/api/users/me/permissions` 可用（本线所有接口依赖它做鉴权）
- [ ] 项目模板种子数据就位（6 个模板 × 4 个预置角色）

## 1. 任务清单

| 编号 | 任务 | 涉及表 | 接口 | 前端页面 | 依赖 |
| --- | --- | --- | --- | --- | --- |
| T2-01 | 团队与成员：邀请、激活、席位校验、停用 | `tenant` `tenant_member` `tenant_invite` | `/api/teams`、`/api/teams/{id}/members*` | `TeamMemberList.vue` | T1-07 |
| T2-02 | 团队角色与菜单：CRUD、分配权限/菜单、启停 | `tenant_role` `tenant_menu` `tenant_role_permission` `tenant_role_menu` | `/api/teams/{id}/roles*`、`/menus` | `TeamRoleList.vue` | T2-01 |
| T2-03 | 建项目：直建 + 申请制；从模板复制角色与菜单 | `project` `project_template` `project_template_role` `project_apply` `project_apply_member` | `POST /api/projects`、`/api/project-applications*` | `ProjectCreateWizard.vue` | T2-02 |
| T2-04 | 项目成员与项目角色分配 | `project_member` `project_role` `project_member_role` | `/api/projects/{id}/members*` | `ProjectMemberPanel.vue` | T2-03 |
| T2-05 | 阶段：拆分、阶段负责人、阶段验收单 | `project_phase` `phase_acceptance` | `/api/projects/{id}/phases*`、`/api/phases/{id}/acceptances` | `PhaseBoard.vue` | T2-04 |
| T2-06 | 任务：CRUD、完成条件、提交、验收、退回 | `task` `task_condition` `task_collaborator` `task_event` | `/api/tasks*`、`/submission`、`/verification` | `TaskList.vue` `TaskDetail.vue` | T2-05 |
| T2-07 | 任务延期：申请、审批、回写截止日 | `task_delay_apply` `task_event` | `/api/tasks/{id}/delay-applications*` | `TaskDelayDialog.vue` | T2-06 |
| T2-08 | 任务依赖与甘特数据 | `task_dependency` | `/api/tasks/{id}/dependencies`、`/api/projects/{id}/gantt` | `ProjectGantt.vue` | T2-06 |
| T2-09 | 周计划（主线）：新建、发布、任务排入 | `week_plan` `plan_item` | `/api/plans/weeks*` | `WeekPlanBoard.vue` | T2-06 |
| T2-10 | 日计划（周下拆分）：生成、编辑、提交锁定、解锁 | `daily_plan` `plan_item` | `/api/plans/daily*` | `DailyPlanList.vue` | T2-09 |
| T2-11 | 工作台看板：以周计划为主线的进度视图 | `week_plan` `daily_plan` `task` | `GET /api/reports/workbench` | `WorkbenchBoard.vue` | T2-09 |
| T2-12 | 统计报表：完成率趋势、成员负载、延期分布 | 聚合查询 | `GET /api/reports/*` | `components/charts/*`（ECharts） | T2-11 |
| T2-13 | **阶段复盘归档**：验收通过自动生成文档骨架并回填 `retro_doc_id` | `project_phase.retro_doc_id` `project_doc` | `POST /api/phases/{id}/retrospective` | `PhaseRetroPanel.vue` | T2-05 |

## 2. 验收清单

### 2.1 验收人规则（本线最容易做错，逐条测）

- [ ] 三种策略都实现：`PHASE_OWNER`（阶段负责人）／`PROJECT_OWNER`（项目负责人）／`DESIGNATED`（指定验收人）
- [ ] 验收人**不能是任务负责人本人**：自验被数据库 `chk_task_no_self_verify` 拦住，接口返回 `409`
- [ ] `DESIGNATED` 时若未配置 `default_verifier_member_id`，建项目即失败（`chk_project_verifier`）
- [ ] 指定验收人必须是项目在册成员，移出项目后不能继续验收
- [ ] 阶段验收：提交人 ≠ 验收人（`chk_phase_accept_sep`）；驳回后重提 `round + 1`，历史轮次不覆盖

### 2.2 任务状态机

- [ ] `TODO→DOING→SUBMITTED→DONE` 正常流转；`TODO` 直接跳 `DONE` 返回 `409`
- [ ] 提交前必选完成条件未勾完 → `409`，并在 message 里指出缺哪一条
- [ ] 驳回后进入 `REJECTED`，可 `REOPENED` 重做；每次流转写 `task_event`
- [ ] 并发验收用 `version` 乐观锁，冲突返回 `409`

### 2.3 计划层级（周 → 日）

- [ ] 工作台以**周计划为主线**：一屏看到本周各成员的计划、进度、延期
- [ ] 日计划必须挂在当周周计划下：`daily_plan.week_plan_id` 非空，且 `plan_date` 落在 `week_start ~ +6`，跨周返回 `409`
- [ ] 同一任务不能重复排进同一计划（`uk_plan_task`）
- [ ] 计划条目工时合计 > 计划工时 → 拒绝并提示
- [ ] 提交后的日计划锁定，编辑返回 `409`；项目负责人可解锁（只看不代填）

### 2.4 延期与依赖

- [ ] 单次 ≤ 7 天、累计 ≤ 2 次、新截止 > 原截止，三者全部服务端校验（库内 CHECK 兜底前两条）
- [ ] 审批人 ≠ 申请人；已逾期申请必须填补救计划
- [ ] 任务依赖自依赖被拒；两跳成环（A→B 且 B→A）被拒；多跳成环服务层 DFS 检测

### 2.5 租户隔离与越权

- [ ] 所有项目/任务查询自动带 `tenant_id`；手写 XML 不重复写条件
- [ ] 拿别的租户的 `projectId` 请求 → `403`
- [ ] 同一人在两个项目角色不同，权限不叠加

### 2.5.1 任务查询性能

- [ ] 「我的任务」`GET /api/users/me/tasks` 在单人在办 500 条时 P99 < 100ms，`EXPLAIN` 命中 `idx_assignee_status`
- [ ] 「待我验收」命中 `idx_verifier_status`，`type=ref`，无 filesort
- [ ] 项目任务看板命中 `idx_project_status_due`，`ORDER BY due_date` 不产生 filesort
- [ ] 逾期扫描任务命中 `idx_tenant_due`，不出现全表扫
- [ ] 任务列表用游标分页，翻到第 100 页耗时不随页码增长
- [ ] 新增查询若 `EXPLAIN` 出现 `type=ALL`，视为缺陷不算完成

### 2.6 阶段复盘

- [ ] 阶段验收通过后自动生成复盘文档（骨架含：目标 / 实际 / 延期原因 / 改进项），回填 `project_phase.retro_doc_id`
- [ ] 幂等：重复触发返回同一篇文档，不重复创建
- [ ] 文档归项目文档库，权限与项目一致；生成后给阶段负责人发通知

### 2.7 交付定义（DoD）

- [ ] 状态机集中在单一 Service 方法：校验状态 → 校验条件 → 变更 → 写审计 → 发事件
- [ ] 列表接口分页上限 100，禁止全表返回
- [ ] 前端图表统一 ECharts，按需引入，空数据渲染空态
- [ ] `mvn test` 通过，本清单全部勾选
