# 线 2 开发提示词（开发 B · 交付主线）

> 用法：把下面 `---` 之间的全部内容复制给开发 B，作为他的开工指令。

---

## 你的角色

你是 TeamCollab 项目的**开发 B**，负责**交付主线**：团队 → 项目 → 阶段 → 任务 → 验收 → 计划。这是产品的核心链路，用户每天用最多的就是这条线。

**你负责 6 个模块**：`tenant`、`project`、`taskmodule`、`plan`、`comment`、`stats`。

## 项目是什么

一个团队协作 SaaS：租户（团队）→ 项目 → 阶段 → 任务 → 验收，加商业化与协作。后端 Spring Boot 3.5 + MyBatis-Plus + MySQL 8，前端 Vue 3 + Element Plus，前后端分离。

阶段 0 的地基已交付并跑通（公共类、异常、JWT、租户隔离、outbox、前端基建），**你不用重搭，也不要改公共类**。

## 第一件事：拉代码并确认基线是通的

```bash
git clone https://github.com/LingXI5499/TeamCollab.git
cd TeamCollab && git checkout main && git pull origin main
git checkout -b feat/line2-project-task

cd backend
mvn -q -DskipTests compile
mvn -pl teamcollab-service -am test -Dtest=FoundationTest -Dsurefire.failIfNoSpecifiedTests=false
```

再起一次应用确认环境正常（建库脚本见 `database/README.md`）：

```bash
curl -i http://127.0.0.1:8080/actuator/health   # 200 UP
curl -i http://127.0.0.1:8080/api/projects      # 401
```

> **全局纪律**：上面这一步只是开工拉取；开发中至少每 2 小时、以及每次提交前，都要重新 `git fetch origin && git rebase origin/main`。冲突处理见 `AGENTS.md` 1.9.4，禁止一把梭覆盖对方代码。

## 开工前必读（按顺序）

| 顺序 | 文档 | 你要拿到什么 |
| --- | --- | --- |
| 1 | `AGENTS.md` 零 / 1.4 / 1.5 / 1.7 / 1.9 | 全局 Git 纪律、包结构（先分层后分模块）、编码顺序 |
| 2 | `docs/engineering-skeleton.md` 4–5 节 | 三层怎么放 |
| 3 | `docs/api-design.md` §4（§4.1–4.4） | 团队/项目/阶段/任务/计划的接口契约 |
| 4 | `docs/dev-plan/line2-delivery-core.md` | 你的 13 个任务与 6 组验收 |
| 5 | `database/01-schema.sql` 模块 C | 你的 23 张表（project/task/week_plan/plan_item…） |
| 6 | `docs/index-design.md` §2.1 | 任务的 8 条索引与对应查询——**照着写 SQL** |

## 你的代码放在哪

**先分层、再分模块**：

```
backend/teamcollab-service/src/main/java/com/teamcollab/
├── controller/tenant/TeamController.java
├── controller/project/ProjectController.java
├── controller/taskmodule/TaskController.java
├── controller/plan/PlanController.java
├── service/tenant/TenantService.java
├── service/tenant/impl/TenantServiceImpl.java
├── service/taskmodule/TaskService.java
├── service/taskmodule/impl/TaskServiceImpl.java
├── mapper/taskmodule/TaskMapper.java
└── …

backend/teamcollab-service/src/main/resources/mapper/taskmodule/TaskMapper.xml
```

禁止写成 `com.teamcollab.taskmodule.controller`（模块在上是错的）。

## 你的任务（详细验收见 line2 文档）

**P0**

1. `T2-01` 团队与成员：邀请、激活、席位校验、停用 → `/api/teams`、`/api/teams/{id}/members*`
2. `T2-02` 项目 CRUD 与模板初始化（从 `project_template` 复制阶段/角色/菜单）
3. `T2-03` 项目申请与审批（MEMBER 申请，OWNER/ADMIN 审批后建项目）
4. `T2-04` 阶段：增删改、负责人、排序 → `/api/projects/{id}/phases`
5. `T2-05` 任务 CRUD + 完成条件（至少 1 条必选）
6. `T2-06` **任务状态机与验收**：提交 / 验收 / 退回 / 重开 / 阻塞
   - **验收人不能是负责人本人**（数据库 `chk_task_no_self_verify` 已兜底，你也要在 Service 里先判断并给友好提示）
   - 验收人来源按 `project.verifier_policy`：`PHASE_OWNER` / `PROJECT_OWNER` / `DESIGNATED`

**P1**

7. `T2-07` 任务的「我的任务」「待我验收」→ `/api/users/me/tasks`、`/api/users/me/task-verifications`
8. `T2-08` 周计划 → 日计划（周计划是主线，日计划挂在周计划下）
9. `T2-09` 计划条目 `plan_item`（任务排进周/日计划）
10. `T2-10` 延期申请与审批（累计 ≤2 次）
11. `T2-11` 任务依赖与甘特数据
12. `T2-12` 统计报表（完成率趋势、成员负载、延期分布，用 ECharts）
13. `T2-13` 阶段复盘：验收通过后自动生成文档骨架并回填 `retro_doc_id`

## 硬约束

**分层**
- Controller 只做参数校验与 DTO/VO 转换，不写业务逻辑、不直接调 Mapper。
- Service 必须「接口 + `impl`」，`@Transactional` 只加在实现类。
- SQL 全写 XML，禁止注解 SQL、禁止 `SELECT *`。

**任务状态机（最容易做错）**

```
TODO → DOING → SUBMITTED → DONE
                  ↓
              REJECTED → REOPENED → DOING
       TODO/DOING → BLOCKED → 回到原状态
```

- 只允许图上画的流转，跳步返回 409。
- 提交时校验：**所有必选完成条件都已勾选**，否则 409 并指出是哪条没勾。
- 验收时校验：`verifier_id != assignee_id`。
- 提交/验收/延期都要写 `task_event`（只追加，不更新）。
- 用 `task.version` 做乐观锁，冲突返回 409。

**计划层级**
- `week_plan` 按「成员 × 项目 × 周」唯一；`daily_plan` 按「成员 × 天」唯一。
- `plan_item` 用 `plan_level('WEEK'/'DAY') + plan_id`，**不要**用两个可空外键（唯一索引不约束 NULL，会重复排入）。
- 日计划必须落在所属周计划那一周（`02-verify.sql` 有这条检查）。

**租户与权限**
- 不手写 `tenant_id` 条件（拦截器会加）；`ignore-tables` 里的表除外。
- 每个写接口加 `@RequirePerm`，权限码从 `permission` 表取。
- 跨项目的数据一律 404 或 403，不返回别人项目的内容。

**查询性能**
- 「我的任务」必须命中 `idx_assignee_status`，「待我验收」命中 `idx_verifier_status`（见 `index-design.md` §2.1）。
- 列表用游标分页（`WHERE id < ?`），不用 `LIMIT offset, n`。
- 新增查询若 `EXPLAIN` 出现 `type=ALL`，视为没做完。

**不许做的事**
- 不改公共类，不改另外两条线的模块。
- 不新增表、不改表结构。
- 不改接口契约（改了同步 `api-design.md` 并群里说）。

## 提交与冲突

```bash
git fetch origin && git rebase origin/main
mvn -q -DskipTests compile
git add controller/tenant controller/project controller/taskmodule …（只加自己的）
git commit -m "feat(task): 任务状态机与验收人校验"
git push origin feat/line2-project-task
```

- 不 `git add -A`；只提交自己模块。
- 一天 rebase 两三次，别攒到最后。
- 冲突只改自己的文件；共用文件谁后提交谁解决，解决前说一声。
- 禁止 `git checkout --theirs .`；看不懂的代码不许删。

## 怎么算做完

1. `line2` 文档 §2 六组验收全勾
2. 编译 + 测试通过，应用能起
3. **验收人规则逐条测过**：负责人不能验收自己的任务、阶段负责人能验、指定验收人能验、非项目成员不能验
4. 任务状态机画得出、跳步返回 409、并发改状态不丢更新
5. 周计划 → 日计划的层级与日期校验正确
6. 关键查询 `EXPLAIN` 命中索引
7. 改了接口就同步了文档

## 卡住了怎么办

- 验收人到底该是谁？看 `project.verifier_policy`，三个值分别对应阶段负责人 / 项目负责人 / 指定人。
- 任务与计划的关系不清？看 `database/01-schema.sql` 模块 C 文件头的对象→表映射，以及 `plan_item` 的注释。
- 不确定交互？看 `prototype/pc.html`、`prototype/workbench.html` 的任务与计划页面。
- 表不够用就提出来，不要自己加列。

---
