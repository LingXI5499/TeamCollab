# TeamCollab 业务闭环审查报告
> **路径说明**：本报告为 2026-11-30 的历史快照，文中 `database/schema/`、`database/init/`、`database/migration/` 已于 V1.3 合并为 `database/01-schema.sql`、`03-seed.sql`、`02-verify.sql`；原文保留以记录当时问题。

> 审查对象：`E:\code\xszx\task`（commit `ac00a24` + 未跟踪的 `docs/TeamCollab-业务闭环设计-V1.0.html`）
> 审查日期：2026-11-30
> 审查范围：17 个原型、V1.2 开发规划、业务闭环设计 V1.0、接口设计、41 张表与初始化数据、前后端骨架、README/AGENTS
> 审查方法：六要素闭环判定（入口 → 动作 → 状态 → 权益 → 审计 → 回退）+ 跨文档一致性核对 + 市场成熟方案对标
> 交叉验证：计费退款、RBAC/模板、市场对标、事实核查四个独立审查视角；关键数字已回查 SQL/原型/文档
> 报告性质：**审查意见，不是新的需求基线**。正式基线仍应以评审后的 V1.3 为准。
> 后续落地：本报告结论已落成 **[V1.3 修订包](../v1.3/README.md)**（权限目录、状态机、迁移 SQL、模板 Schema、原型修改清单、25 条验收用例）。

---

## 0. 一页结论

### 0.1 两个结论，必须分开说

| 视角 | 结论 | 说明 |
| --- | --- | --- |
| 作为 6 周答辩 Demo | **核心协作主线基本可演示，约 70% 闭环** | 登录 → 团队 → 项目 → 阶段 → 任务 → 完成条件 → 提交/验收 → 周/日计划 → 通知/群聊，这条线在原型里能走通；平台开通租户、订单支付也有演示态 |
| 作为可商业化 SaaS | **未形成业务闭环，约 35%** | 身份模型、订阅权益、退款/发票/券、模板/角色数据模型、客服 SLA、合规与运维均存在硬缺口；当前是“高保真演示 + 设计稿”，不是“可收费系统” |

**一句话判断：原型能讲清业务，但数据模型和契约撑不起业务；商业链路只有“展示闭环”，没有“状态闭环”。**

### 0.2 评分卡

| 维度 | 分数（0–5） | 判断 |
| --- | --- | --- |
| 1. 原型主链路闭环 | 3.0 | 任务/计划主线可演示；商业、治理、客服多处断点 |
| 2. 平台/租户双端角色闭环 | 2.0 | 职责边界讲得清，角色口径与数据模型未统一 |
| 3. 套餐/下单/订单/退款闭环 | 1.5 | 有页面、有表、有公式，但权益/退款/发票/券未闭环 |
| 4. 客服作用与超管区别 | 3.0 | 设计合理，SLA、授权审批、工单闭环落地不足 |
| 5. 项目模板与角色权限菜单 | 1.5 | 6 个名义模板，缺内容、版本、角色权限关联 |
| 6. 页面数量与商业化 | 2.5 | 54 个交互页偏协作，缺客户旅程与财务页 |
| 7. 开发文档齐全度 | 3.0 | 内容丰富但多套基线冲突，不可直接执行与验收 |
| 8. 未发现/未说明项 | 1.5 | 身份、合规、安全、运维、计量等大量空白 |
| **综合** | **2.2** | **Demo 可用，商业化未闭环** |

### 0.3 五个必须立即修的断点

1. **没有全局用户，只有“租户内成员”**：`tenant_member` 同时存邮箱、密码、团队身份，同一自然人加入多个团队没有统一账号；与“一人多团队/多项目”的目标直接冲突。
2. **没有订阅权益快照**：`tenant.plan_code/seat_limit` 是可变字段，没有 `tenant_subscription`；支付成功后“权益生效”、退款后“权益回收”都没有承载对象。
3. **模板与角色模型是空壳**：`project_template` 只有编码/名称/版本，`template_role` 没有权限/菜单关联，没有阶段/任务蓝图；`tenant_role_template` 根本不存在。所谓“项目级 RBAC 从模板继承”无法落地。
4. **多套基线互相打架**：表数量 30/41/46、团队身份 2/3/4/5、平台权限 13/18/34、租户权限 18/27/40、订单状态 7/9、页面 51/54。开发无法判断以哪个为准。
5. **商业链路只有前端演示**：租户端没有退款申请、发票申请入口；PC 结算页虽有券码输入，但没有券表/接口/核销/退款处理；支付回调、权益发放、退款执行/回调、对账均无接口契约与实现。

---

## 1. 审查方法与边界

### 1.1 什么叫“闭环”

本报告用六个要素判定一条业务链是否闭环：

| 要素 | 要回答的问题 | 不满足的表现 |
| --- | --- | --- |
| 入口 | 谁从哪个页面/接口发起 | 只有平台侧入口，租户无法发起 |
| 动作 | 发起后服务端做什么、校验什么 | 前端 toast，服务端无契约 |
| 状态 | 状态机是否唯一、可流转、可回退 | 页面 9 态、数据库 7 态 |
| 权益/结果 | 业务结果写到哪张表、谁可见 | 只有页面文案，没有数据落点 |
| 审计 | 谁在何时做了什么、失败是否记录 | 只有成功日志、无 trace |
| 回退 | 失败/超时/驳回/重试怎么办 | 没有补偿、没有重试、没有回滚 |

### 1.2 审查边界

- **后端**：除启动类外全部是 `package-info.java`，没有业务代码；因此“闭环”判断针对原型、接口契约、数据库模型，不针对运行系统。
- **前端**：只有 1 个占位页 `WorkbenchHome.vue` 与 1 条路由；原型是独立单文件 HTML，不等于已实现页面。
- **数据库**：41 张表是真实 DDL，但 `database/migration/` 只有 `.gitkeep`，没有 Flyway 迁移；schema 不是可重复部署的迁移链。
- **文档**：V1.2 是“唯一基线”，但未跟踪的《业务闭环设计 V1.0》实际更完整，二者未合并。

---

## 2. 原型是否闭环

### 2.1 页面数量：不是 51，是 54 + 7

| 端 | 文件 | 实际交互页 | README/规划口径 | 差异 |
| --- | --- | --- | --- | --- |
| 统一登录 | `prototype/login.html` | 1 | 1 | 一致 |
| 平台后台 | `prototype/admin.html` | 10 | 10 | 一致 |
| 团队后台 | `prototype/team-admin.html` | 15 | 15 | 一致 |
| PC 成员端 | `prototype/pc.html` | **13** | **10** | 少算 3 页（`task`、`project`、`daily` 被并入） |
| 微信小程序 | `prototype/mobile.html` | 15 | 15 | 一致 |
| **五端合计** |  | **54** | **51** | +3 |
| 客服工作台 | `prototype/support.html` | 7 | 未计入五端 | 未纳入页面地图 |
| 静态分析页 | index/help/members/modules/rules/truth/roles/scope/design/api 等 | 11 | 未计入 | 作为说明页，不是业务页 |

**结论**：页面数量本身不是主要问题，问题是“页面地图/菜单/权限”三套计数互相对不上：团队菜单写 8 项，团队后台实际 15 页；平台菜单写 10 项，闭环设计 V1.0 又要加“项目模板/经营分析/操作日志”到 13 项。

### 2.2 已闭环/可演示的链路

| 链路 | 已走通的步骤 | 证据 | 判定 |
| --- | --- | --- | --- |
| 登录与身份 | 账号识别 → 平台/团队/成员落地 → 退出 | `login.html`、`pc.html` 账号菜单 | 可演示 |
| 平台开通租户 | 3 步向导 → 成功态 → 写入列表 → 生命周期抽屉 → 重发激活 | `admin.html` 的 `onboarding` / `tenants` / `modal-tenant` | 可演示 |
| 团队初始化 | 团队资料 → 邀请成员 → 默认模板/规则 → 完成 | 仅 `pc.html` 的 `modal-team-init` | 半闭环（放错端） |
| 建项目 | 基本信息 → 阶段与成员 → 快照 → 项目详情 | `pc.html` 的 `modal-project`、`mobile.html` 的 `create` | 半闭环（团队后台缺失） |
| 任务协作 | 建任务 → 完成条件 → 执行 → 提交待确认 → 验收/退回 | `pc.html` 的 `task`、`team-admin.html` 的 `board`、`mobile.html` 的 `task` | 原型闭环 |
| 周/日计划 | 周排期 → 日计划 → 工时 → 日报 → 提交锁定 | `pc.html` 的 `week`/`daily`、`team-admin.html` 的 `weekly`、`mobile.html` 的 `plan` | 原型闭环 |
| 通知/群聊 | 未读 → 已读 → 深链 → 群聊/项目群/私聊 | `team-admin.html` 的 `notifications`/`chat`、`mobile.html` 的 `chats`/`chatroom` | 原型闭环 |
| 订单支付 | 选套餐 → 订单 → 支付 → 成功态 → 账单 | `pc.html`/`team-admin.html`/`mobile.html` 的 `billing`/`pay` | 仅演示态 |

### 2.3 断点清单（按严重度）

| # | 断点 | 影响 | 证据 |
| --- | --- | --- | --- |
| 1 | 租户端没有“发起退款”入口 | 退款只能平台代录，租户无法自助；与“组长申请、客服受理”矛盾 | `team-admin.html`/`pc.html`/`mobile.html` 中“申请退款”出现 0 次；只有 `admin.html` 有 `modal-refund-apply` |
| 2 | 优惠券只有 PC 结算页一个输入框 | 券只能平台建，移动端/团队后台无法使用；PC 输入也无表/接口/核销支撑；FN-33 不闭环 | `pc.html` `modal-checkout` 有 `coCoupon/applyCoupon`；`mobile.html` `pay` 无券；`team-admin.html` 优惠券出现 0 次 |
| 3 | 发票只有列表，没有申请/抬头/红冲流程 | 开票是“按钮 + toast”，没有表单、没有状态流转 | `team-admin.html` `billing` 有“抬头管理/申请补开”按钮，但无对应 modal；`admin.html` 只有“开票”按钮 |
| 4 | 客服只读授权只有客服侧“申请”，租户侧没有审批入口 | 授权链断在租户侧；`support_grant` 没有申请人/审批人/状态机 | `support.html` `auth` 页；`team-admin.html` 客服助手仅有“申请/撤销授权”按钮 |
| 5 | 租户没有“我的工单/进度”页 | 提交工单后看不到处理状态，服务链不闭环 | `team-admin.html` 客服助手只有“提交工单”入口；`support.html` 有队列但租户不可见 |
| 6 | 团队后台没有“新建项目”向导 | 组长主治理端不能建项目，只能去 PC/小程序，信息架构错位 | `team-admin.html` 只有 `data-toast` 按钮，无 `modal-project`；`pc.html` 有完整向导 |
| 7 | 团队初始化放在 PC，而不是团队后台 | 新租户 owner 首次登录应进团队后台初始化，实际入口在 PC | `pc.html` `modal-team-init`；`team-admin.html` 无初始化向导 |
| 8 | 平台模板管理放在 PC 的“平台控制台”，不在 `admin.html` | 平台后台缺“项目模板”页，模板无法发布/版本/差异 | `pc.html` `platform` 页有“项目模板/新增模板”；`admin.html` 10 页无模板页 |
| 9 | 平台“超管转让”只在 PC 控制台有按钮 | `admin.html` 平台账号页无转让入口，唯一超管无法在正式后台交接 | `admin.html` `admins` 按钮无“转让”；`pc.html` `platform` 有“转让” |
| 10 | 平台财务/成本/利润页缺失 | 闭环设计 V1.0 的“经营看板/成本录入”没有页面；看板只有 MRR/GMV | `admin.html` `dashboard` 只有收入指标；无 `finance` 页 |
| 11 | 页面文案承诺与数据库字段不匹配 | 目标、起止、工时、阻塞、时区、Logo 等均无字段 | 见第 9 节 |
| 12 | 部分跨页深链依赖 hash，但多数原型无 `hashchange` 监听 | 同一页内点 `#orders`/`#members` 不会切换（PC 有监听，admin/team-admin/mobile/support 没有）；跨页打开可用 | `admin.html`/`team-admin.html`/`mobile.html`/`support.html` 只在初始化读一次 `location.hash` |

### 2.4 结论

- **任务/计划主线**：原型层面闭环，可以演示“建项目 → 拆阶段 → 建任务 → 完成条件 → 提交 → 验收 → 计划/日报 → 通知”的完整故事。
- **商业/治理/服务线**：只有“页面 + 文案”，缺“入口对端、状态落库、失败回退”。不能称为闭环。
- **页面放置**：`team-admin`（组长治理端）缺项目创建与初始化，`pc`（成员执行端）反而有平台控制台、角色权限、账单、审计，端与角色的边界没有在 IA 上收口。

---

## 3. 平台端与租户端的角色/功能闭环

### 3.1 平台端：职责设计是对的，权限账本是错的

设计上的两个角色是合理的：

| 角色 | 定位 | 能做什么 | 不能做什么 |
| --- | --- | --- | --- |
| 超级管理员（唯一） | 规则制定 + 员工管理 + 退款终审 + 兜底 | 平台 RBAC/菜单/账号、套餐价格、模板发布、成本录入、退款终审、审计导出 | 不日常替客服干活；不读租户任务正文；不能新增第二个超管 |
| 平台客服（可增配） | 租户全生命周期服务链 | 注册/开通/激活、订单查询/催付/开票、退款受理初审、工单/回访、只读授权申请 | 不做退款终审、不改 RBAC/菜单/角色、不任命员工、不看成本净利 |

这个“客服碰事不碰钱、超管碰规则和终审”的划分，比很多早期 SaaS 的“六个管理员各管一摊”更成熟。**注意：AGENTS/FN-06/README/database README 里的“6 类平台角色”应降级为“6 类岗位权限组”**——V1 只建 2 个可登录角色，运营/财务/审计/运维只预埋权限码，规模触发后再拆，否则就是 6 个空角色。

但落地有三处硬伤：

1. **权限数量三套口径**：初始化 SQL 只插了 13 个平台权限点（`database/init/01-seed-platform.sql:50-64`）；`admin.html` 里能检索到的 `platform:*` 只有 18 个；`roles.html`/V1.2 却写“34/34、28/34”。**“34”不是一个可枚举的权限目录，只是文案数字。**
2. **角色模板混域**：`admin.html` 的角色管理页把“租户角色模板 5 个”（OWNER/ADMIN/MEMBER/VIEWER/PROJECT_LEAD）放在平台后台维护，但数据库没有 `tenant_role_template` 表；`project_template` 也不承载租户角色模板。平台客服按规则可以维护“项目模板”，而项目模板又被描述为“预置角色/权限/菜单”，这与“客服不能分配 RBAC”直接冲突。
3. **唯一超管没有数据库兜底**：`platform_role.is_unique` 只是一个标记字段（`database/schema/01-platform.sql:24-37`），没有部分唯一索引/约束阻止两个账号绑定 `PLATFORM_SUPER_ADMIN`；`platform_admin_role` 只保证同一账号不重复绑定同一角色。README 说“唯一索引保证”不成立。

### 3.2 租户端：概念清楚，身份层级没收口

现有说法至少有五种：

| 来源 | 团队级身份 | 项目级角色 | 问题 |
| --- | --- | --- | --- |
| `AGENTS.md` | OWNER / ADMIN | 项目角色自定义 | 最严格，但把 MEMBER 排除在团队身份之外，与 schema 不一致 |
| `database/schema/02-tenant.sql` | OWNER / ADMIN / MEMBER | 项目角色 | MEMBER 是团队身份，但没有 VIEWER |
| V1.2 文档默认角色矩阵 | OWNER / ADMIN / MEMBER / VIEWER | 项目角色 | 把 VIEWER 当团队身份，与“团队级只有两个”冲突 |
| `admin.html` 角色管理 | 5 个“租户角色模板”：OWNER/ADMIN/MEMBER/VIEWER/PROJECT_LEAD | 项目角色 | 把项目负责人做成租户级模板，概念错误 |
| `team-admin.html` 成员页 | 筛选：组长/管理员/负责人/成员/观察员 | 项目角色 | “负责人/观察员”既是团队筛选又是项目角色 |
| `members.html` | 文案说“团队级只有组长/管理员两个” | 项目角色 | 但成员卡里又出现“团队 VIEWER 6/27” |
| 《业务闭环设计 V1.0》 | OWNER / ADMIN / MEMBER 三个 | 项目角色（含观察员） | 最干净，但未落到 schema/原型 |

**建议的唯一口径：团队身份 3 个（OWNER/ADMIN/MEMBER），不设团队级 VIEWER；观察员、项目负责人、测试负责人等都是项目角色。** 这样：
- 与 `tenant_member.team_role` 的 OWNER/ADMIN/MEMBER 一致；
- 与 `project_member_role` 的“一人多项目多角色”一致；
- 消除“团队观察员能只读所有项目”的越权风险；
- 与 Jira 的“Global permissions + Project roles”模型一致（见第 10 节）。

**配套口径**：治理身份只算 2 个（OWNER/ADMIN），MEMBER 是默认成员不是管理员；项目角色模板 1 套基础 3 角色（PROJECT_LEAD/PROJECT_MEMBER/PROJECT_VIEWER）+ 行业扩展角色；平台“6 类”降级为“6 类岗位权限组”，V1 不建角色。`AGENTS.md` 第 1.0 节应改为“团队治理身份 2 个 + 成员默认 MEMBER”，避免与 schema 打架。

### 3.3 权限/菜单数量冲突

| 口径 | 出现位置 | 数值 | 能否作为基线 |
| --- | --- | --- | --- |
| 平台权限点 | `01-seed-platform.sql` | 13 | 实际种子，但不完整 |
| 平台权限点 | `admin.html` 可检索 `platform:*` | 18 | 页面演示，不完整 |
| 平台权限点 | `roles.html` / V1.2 | 34 | 文案数字，无目录 |
| 租户权限点 | `admin.html` 权限页 | 18 | 页面演示 |
| 租户权限点 | `admin.html` 角色页 | 27 | 页面演示 |
| 租户权限点 | `team-admin.html` 项目页 | 40（“去重后”） | 页面演示 |
| 项目权限点 | `team-admin.html` 权限页 | 18 | 页面演示 |
| 菜单 | `admin.html` 平台菜单 | 10 | 与 seed 一致 |
| 菜单 | 《业务闭环设计 V1.0》平台菜单 | 13 | 新增模板/经营/操作日志 |
| 菜单 | 团队菜单 | 8 | 但团队后台实际 15 页 |
| 菜单 | 项目菜单 | 8 | PC 端导航是全局的，未按项目切换 |

**结论**：权限和菜单没有“单一事实源”。页面上的数字是手写的，不是从权限目录推导的；这会导致“角色配置页能勾选的权限”和“接口实际校验的权限”对不上。**当前唯一可逐条枚举的只有两份：`01-seed-platform.sql` 的 13 条平台权限、`admin/team-admin` 原型里的 18 条团队/项目权限；27/34/40 都没有明细清单，不能作为基线。**

### 3.4 角色 → 功能 → 业务是否闭环

| 业务 | 平台端 | 租户端 | 判定 |
| --- | --- | --- | --- |
| 租户开通/激活/初始化 | 客服可代建、代初始化；超管可审批 | owner 激活后初始化 | 原型可演示；但初始化在 PC，状态只有 1–4，没有 APPLIED/CLOSED |
| 成员/席位 | 客服可协助；超管可调套餐 | OWNER/ADMIN 邀请/移除；席位校验 | 原型可演示；`tenant_member` 无全局 user，邀请接受后无法跨团队登录 |
| 项目/阶段/任务 | 平台不介入 | OWNER/ADMIN 直建；成员申请；项目角色授权 | 规则讲清；但项目创建只在 PC/小程序，团队后台缺失 |
| 角色/权限/菜单 | 超管维护平台 RBAC；客服只读 | 组长按项目裁剪 | UI 有，数据模型无 `tenant_role_template`/模板权限关联 |
| 账单/退款/发票 | 客服初审、超管终审 | 组长看账单、发起退款/开票 | 账单可看；退款/开票租户端无入口 |
| 审计 | 平台审计 + 服务审计 | 团队审计 | 只有 `tenant_audit_log`；无 `platform_audit_log`/`login_log` |
| 工单/客服 | 客服工作台 7 页 | 客服助手悬浮球 | 租户可提交，不能跟踪；授权无审批 |

---

## 4. 订阅套餐、下单、订单、退款是否闭环

### 4.1 套餐与定价

**现状**：4 档套餐（Starter/Team/Business/Enterprise），有月价、年付折扣、席位/项目上限、审计天数、自定义角色上限；但：

- `package_plan` 没有**席位单价**（`database/schema/01-platform.sql:100-115`），而闭环设计 V1.0 的公式需要“超出席位 × 席位单价”；原型里至少出现四套价格：¥20/席/月（`team-admin.html` 增购 2 席 ¥40）、¥30/席/月（V1.0 示例）、¥44/席/月（PC +5 席 ¥220）、¥50/席/月（`admin.html` 4 席 ¥200、PC +2 席 ¥100）。
- 没有**功能权益字段**（`feature_json`）、没有**套餐版本**、没有存储/API 配额、没有试用天数、没有超额单价。
- Enterprise 写“¥1,299 起/月、50+ 席”，但页面又出现 28/50、20+ 席、合同价，缺少“合同价/账期/折扣”的承载字段。
- 套餐价格变更没有版本，历史订单无法按“下单时价格快照”重算。

**判定：半闭环（展示层）**。定价规则讲得清，数据模型撑不住。

### 4.2 下单与支付

**现状**：原型可以从套餐页进入订单/支付/成功态；`subscription_order` 有金额拆分（subtotal/discount/coupon_amount/payable_amount）、支付渠道、流水号、服务期；`payment_notify` 有 `(channel, trade_no)` 唯一键。

**缺口**：

- 没有**创建订单接口**（`docs/api-design.md` 只在模块映射里提了 `POST /api/billing/orders`，没有请求/响应/错误码/幂等约定）。
- 没有**支付回调接口契约**（验签算法、时间戳、重放窗口、金额核对、幂等返回）。
- 订单没有 `billing_months`、`plan_version`、`coupon_id`、`currency`、`tax_amount`、`auto_renew`、`idempotency_key`。
- 支付成功页直接说“套餐已生效、发票已生成”，但权益生效事务、发票状态都没有落地；`invoice.status` 默认 `PENDING`，与“自动开票”矛盾。
- 没有支付渠道适配器/沙箱；没有主动查单、超时关单、补偿队列的实现设计。

**判定：仅演示**。

### 4.3 订单管理

**现状**：`admin.html` 订单页有 8 环节、退款 7 环节、订单状态机、财务口径、对账说明；列表有订单/退款两张表。

**硬伤**：

- 页面写“订单状态机 7 个状态”，实际列了 **9 个**：已创建/待支付/已支付/已生效/退款中/已退款/**待开票/已开票**/已关闭。开票状态属于 `invoice`，不应混入订单状态机；数据库 `subscription_order.status` 只有 7 个值，没有开票状态。
- 订单列表出现“Starter 转付费 ¥0 → 退款中”“¥0 退款单待超管终审”，违反“只有已支付/已生效可退”的规则；这是演示数据把状态机走通了“形式”，但没走通“资格校验”。
- 年付订单 `¥1,910`（Team 年付 8 折）与退款 `¥1,591.67` 的折算用了 25/30，而不是“未使用月份/总月份”；同一页的文案公式与实际数字不一致。
- 订单没有事件时间线表（`order_event`），详情页只能拼字段；退款没有 `refund_event`。
- 没有“订单关闭/重新下单/续费生成/升级补差/降级生效”的完整状态迁移表。

**判定：半闭环（列表/详情），状态机不闭环。**

**金额/状态硬伤（复核补充）**

| # | 硬伤 | 证据 |
| --- | --- | --- |
| 1 | 退款估算写死“退 90%”，与“按未使用月份折算”文案冲突 | `admin.html` 的 `refundCalcHtml` / `rfCalc` 使用 `amount * 0.9`，不是按已用天数/月份 |
| 2 | 同一笔年付订单，PC 与小程序金额拆分不同 | PC 收银台“套餐小计 ¥4,790、优惠 −¥0”；小程序“小计 ¥5,988、年付优惠 −¥1,198、应付 ¥4,790” |
| 3 | PC 优惠码硬编码 `TEAM100` | `pc.html` `applyCoupon` 只认 `TEAM100`，无券表/接口/校验 |
| 4 | 零金额订单/退款进入审批与渠道 | `ORD-20261129-028`（¥0 转付费）→ `RF-20261129-004`（¥0、待超管终审、无需支付） |
| 5 | 席位单价四套口径 | 设计 Business ¥30/Enterprise ¥40；原型 ¥50/席/月；PC 席位包 +2 席 ¥100/月（=¥50/席）、+5 席 ¥220/月（=¥44/席） |
| 6 | `payment_notify` 只有流水号/报文/验签，没有金额、处理状态、失败原因 | `database/schema/01-platform.sql:146-156` |
| 7 | `subscription_order` 没有账期月数、单价、套餐版本、券 ID、授予状态/重试 | `database/schema/01-platform.sql:118-143` |
| 8 | 没有渠道账单/对账差异池 | 全库无 `channel_bill`/`recon_diff`；只有“导出对账单”toast |
| 9 | 同一订单的“进行中退款”没有唯一约束 | `refund_order` 只有 `refund_no` 唯一，未约束 `order_no + status IN (...)` |
| 10 | 发票没有发票号、原票关联、订单唯一键 | `database/schema/01-platform.sql:207-222` |

### 4.4 权益生效与回收

**现状**：`tenant` 只有 `plan_code/seat_limit/seat_used/renew_date`；没有 `tenant_subscription` 快照。V1.2 的“待建实体清单”把 `tenant_subscription` 列为待建，闭环设计 V1.0 也把它列为 V1.3 新增表，但尚未落 SQL。

**后果**：

- 支付成功 → 只能改 `tenant.plan_code/seat_limit`，没有“本期/历史订阅”的概念；
- 退款 → 没有“回退到上一个快照/降级/缩期”的承载对象；
- 续费/升级/降级/增购 → 无法区分“当前周期”和“下一周期”；
- 配额校验（席位/项目/存储/API）没有统一入口；
- 到期/逾期/冻结（TRIAL/PAST_DUE/SUSPENDED/CLOSED）没有状态机和定时任务。

**判定：缺失。**

### 4.5 退款

**现状**：`refund_order` 表存在（申请人/初审人/终审人、金额拆分、状态机、渠道流水），`refund_notify` 幂等表存在；`admin.html` 有退款工作台与初审/复核按钮；API 有 `POST /api/billing/refunds`（申请）、`POST /api/platform/refunds/{id}/review`、`/approve`。

**缺口**：

- **租户端无发起入口**：`team-admin.html`/`pc.html`/`mobile.html` 都没有“申请退款”；只有平台侧 `modal-refund-apply`。这与“组长申请、客服可代录”不一致。
- **没有拒绝/执行/重试/回调接口**：只有 review/approve；没有 `reject`、`execute`、`retry`、`refund-notify`。
- **没有权益回收**：退款成功后没有 `tenant_subscription` 可回退，也没有“释放超出席位/停用超额自定义角色/红冲发票”的事务设计。
- **没有发票红冲关联**：`refund_order` 没有 `invoice_id/red_flush_id`；`invoice` 没有 `RED` 状态/原发票号。
- **职责分离不完整**：`refund_order` 的 CHECK 只约束 `applicant_id <> reviewer_id`（`database/schema/01-platform.sql:190`），没有约束 `reviewer_id <> approver_id`；如果客服初审、客服终审（同一账号）仍可通过。
- **退款资格没有代码化**：已开票、已使用超过 80%、券抵扣不退、渠道手续费等规则只在文案里。
- **金额公式与数据不一致**：见 4.3。

**判定：半闭环（表 + 平台 UI），业务不闭环。**

### 4.6 发票、优惠券、对账

| 子链路 | 现状 | 缺口 | 判定 |
| --- | --- | --- | --- |
| 发票 | `invoice` 表有抬头/税号/金额/状态；平台有“开票”按钮；团队有“抬头管理/申请补开”按钮 | 无租户申请表单、无发票明细、无红冲、无 PDF/邮件、无税控对接；`invoice` 缺 `invoice_no/tax_rate/tax_amount/red_of/pdf_key` | 仅展示 |
| 优惠券 | `admin.html` 有券列表/新建券弹窗；`pc.html` 结算页有券码输入；文案有“单笔最多一张、年付可叠加、退款按比例回收” | 无 `coupon`/`coupon_redemption` 表、无 API；PC 券码硬编码 `TEAM100`，移动端/团队后台无入口；无并发防超发、无退款券处理 | 仅展示 |
| 对账 | 文案有“渠道流水=平台订单=财务凭证，差异归零才能关账” | 无对账表/任务/差异池/红字凭证；无渠道账单导入 | 仅文案 |

### 4.7 最小可商业化闭环（建议）

1. `package_plan` 增加 `seat_price`、`feature_json`、`plan_version`、`trial_days`、`storage_gb`、`api_limit`、`effective_from/to`。
2. 新增 `tenant_subscription`（当前权益快照，唯一 `tenant_id` + 版本）与 `tenant_usage_snapshot`。
3. `subscription_order` 增加 `billing_months`、`plan_version`、`coupon_id`、`currency`、`tax_amount`、`auto_renew`、`idempotency_key`；新增 `order_event`。
4. `refund_order` 增加 `invoice_id`、`reason_code`、`evidence`、`retry_count`、`version`；CHECK 增加 `reviewer_id <> approver_id`；新增 `refund_event`。
5. `invoice` 增加 `invoice_no`、`tax_rate`、`tax_amount`、`red_of_invoice_id`、`pdf_key`、`applicant_id`。
6. 新增 `coupon`、`coupon_redemption`（`(coupon_id, tenant_id, order_no)` 唯一，状态 LOCKED/USED/RELEASED）；新增 `channel_bill`（渠道账单，`(channel, trade_no, type)` 唯一）与 `recon_diff`（对账差异池）。
7. 新增 `tenant_apply`（开通申请）、`operation_log`（统一账本）、`outbox_event`（MQ 可靠投递）。
8. `payment_notify` 增加 `amount/currency/processed/fail_reason`；`tenant_subscription` 建议 append-only（`tenant_id + seq` 唯一，`prev_id` 链式回退），退款/续费/升级都追加新快照，不原地改。
8. 状态机：订单 7 态（CREATED/PENDING/PAID/EFFECTIVE/REFUNDING/REFUNDED/CLOSED）+ 发票独立 4 态（PENDING/ISSUED/VOID/RED）+ 退款 7 态（APPLIED/REVIEWING/APPROVED/REFUNDING/REFUNDED/REJECTED/FAILED）。
9. 接口：下单、查单、关单、支付回调、退款申请/初审/终审/拒绝/执行/回调、发票申请/开具/红冲、券校验/锁定/核销、订阅查询/权益校验。
10. 验收：回调重放 10 次只生效 1 次；前端改价被服务端重算拒绝；退款双人不同账号；退款后权益立即回收；券并发核销不超发。

---

## 5. 客服的实际作用与超级管理员的区别

### 5.1 设计上的区别（这部分是项目亮点）

| 维度 | 平台客服 | 超级管理员 |
| --- | --- | --- |
| 定位 | 租户全生命周期服务链 | 规则制定 + 员工管理 + 终审 + 兜底 |
| 注册/开通/激活 | 日常负责 | 能力包含，不日常做 |
| 订单/账单/开票 | 查询、催付、协助开票 | 能力包含 |
| 退款 | 受理 + 初审（核事实） | 终审（定金额、执行） |
| 工单/回访 | 受理、派单、回访 | 兜底 |
| 只读授权 | 申请 | 可批（也应走租户授权） |
| RBAC/菜单/角色 | 无权 | 唯一维护人 |
| 员工任命 | 无权 | 唯一任命人 |
| 成本/毛利/净利 | 不可见 | 可见 |
| 租户任务正文 | 默认不可见 | 默认不可见（同样要授权） |

这个划分符合“事权/财权分离、四眼原则、最小权限”，方向正确。

### 5.2 实际落地缺口

1. **客服工作台是独立应用**：`support.html` 7 页，`admin.html` 里客服只有 6 页；同一身份两套壳，没有统一导航/统一工单入口。客服从 `admin.html?role=support` 进，还是从 `support.html` 进？没有唯一答案。
2. **工单没有 SLA/升级/满意度**：`support_ticket` 只有状态/优先级/处理人，没有 `first_response_at`、`resolve_due_at`、`sla_status`、`csat`、`escalated_to`；帮助页写“超 4 小时未响应自动升级超管”，数据库没有字段/任务。
3. **授权链断在租户侧**：`support_grant` 有 `granter_id`，但租户端没有“待审批授权”列表；客服侧“申请授权”按钮也只是演示。`support_grant` 没有 `request_status`（REQUESTED/APPROVED/REJECTED/EXPIRED/REVOKED）与审批时间。
4. **工单与订单/退款不联动**：账单类工单不能一键带出订单/退款单；退款工单不能回写退款单号。
5. **客服可维护项目模板，但模板含角色/权限**：`rules.html` 写“项目模板：平台客服、超管可增删改”；`roles.html` 写“客服不能分配 RBAC/菜单/角色”。如果模板预置角色/权限/菜单，这两条必有一条不成立。必须把“项目结构模板”和“角色治理模板”拆开，客服只读/只维护结构模板。
6. **超管转让没有正式入口**：`admin.html` 平台账号页没有“转让”；`pc.html` 平台控制台有“转让”按钮。正式后台缺失。
7. **2FA 只在文案里**：登录页/平台账号页写“邮箱 + 2FA”，数据库没有 `two_factor_secret`、`recovery_codes`、`login_log`；没有实现方案。
8. **授权批准人两套说法**：`database/README` 写“由租户组长/管理员授予”，闭环 V1.0 2.1 写“超管可批、客服可申请”；必须统一为“租户 OWNER/ADMIN 审批”，超管只在租户失联时走兜底并写审计。

### 5.3 建议

- 保留 2 个平台角色，但把权限目录做成**可枚举的单一清单**（V1 实际 30–40 个点即可，不要写 34 这个拍脑袋数字）。
- 工单表补 SLA/CSAT/升级字段；客服工作台补“我的待办/超时/回访”视图；租户端补“我的工单”页。
- 授权改为“客服申请 → 租户 OWNER/ADMIN 审批 → 限时只读 → 到期回收”，三张表/三个状态，不要只做一个按钮。
- 项目模板拆成“结构模板（客服可维护）”与“角色模板（仅超管）”；客服对角色模板只读。
- 超管唯一性用数据库约束兜底：`platform_admin_role` 增加 `is_super` 生成列 + 唯一索引，或单独 `platform_super_admin` 表只允许一行。

---

## 6. 项目模板：到底要几个、怎么规定、怎么确认角色权限菜单

### 6.1 现状：6 个“名义模板”，只有 1 个有角色

`database/init/02-seed-template.sql` 插入了 6 个模板：

| 模板 | 角色 | 阶段 | 任务类型 | 权限 | 菜单 |
| --- | --- | --- | --- | --- | --- |
| SOFTWARE 软件项目 | 4 个（LEAD/MEMBER/VIEWER/QA_LEAD） | 无 | 无 | 无 | 无 |
| ENGINEERING 工程项目 | 3 个 | 无 | 无 | 无 | 无 |
| LEGAL 法律项目 | 3 个 | 无 | 无 | 无 | 无 |
| ECONOMIC 经济项目 | 3 个 | 无 | 无 | 无 | 无 |
| THESIS 期末设计 | 3 个 | 无 | 无 | 无 | 无 |
| CUSTOM 自定义 | 0 | 无 | 无 | 无 | 无 |

`project_template` 只有 `tmpl_code/tmpl_name/version/status`，没有 `content_json`、没有发布状态、没有阶段/任务蓝图；`template_role` 只有角色编码/名称/说明，没有权限/菜单关联。**所谓“模板预置角色、权限、菜单、阶段与任务类型骨架”在数据库里只完成了“角色名称”这一步。**

更严重的是文档自相矛盾：

- V1.2 的“项目模板”章节写：**“模板只预置结构：阶段、建议岗位标签、任务类型、建议交付物与完成条件。不预置具体任务，不预置人员，不绑定权限。”**
- 同文档 C03 写：**“继承模板角色 / 权限 / 菜单”**；README 和 `modules.html` 也写“模板预置角色、权限、菜单、阶段与任务类型骨架”。
- 这两句话不能同时成立。如果模板不绑定权限，C03 的“继承权限/菜单”就是空话；如果模板绑定权限，客服维护模板就等于分配 RBAC。

### 6.2 到底要几个？

**不要用“行业数”拍模板数，要用“已验证的交付形态”决定。** 建议分三期：

| 阶段 | 模板数 | 内容 | 判定依据 |
| --- | --- | --- | --- |
| V1（6 周 Demo） | **2 个**：软件项目 + 空白项目 | 软件项目 5 阶段（需求/设计/开发/测试/发布），每阶段 2–3 个任务蓝图；空白项目只有“默认阶段” | 闭环 V1.0 明确 V1 不做工程/法律/经济；seed 其余 5 行无阶段/任务/交付物；Starter/Team 只承诺“软件基础/标准版” |
| V1.5（有 3–5 个真实租户后） | **3 个**：软件 + 工程 + 期末设计 | 三个模板阶段+交付物同构，可共用 `content_json`；工程/期末设计已有 16/7、10/5 的量化草稿 | 由真实客户访谈/试用数据决定；法律/经济需要额外字段（保密/可复现），放到 V2 |
| V2（商业化） | **6 个 + 模板市场** | 增加法律/经济/市场/咨询；允许租户克隆/自定义发布 | 对齐 FN-15“5+1”与 seed 6 行；有模板使用率、完成率、留存数据后再扩 |

**如果答辩必须展示“6 类行业”，可以保留 6 个“展示模板”，但必须标注 4 个为“结构骨架，未配置角色/权限”**，不要让开发误以为它们可用。当前 6 个模板里 5 个只有角色名、没有阶段/任务，属于“半成品”，不如收敛成 2 个完整模板 + 4 个占位。

### 6.3 怎么规定：项目模板 = 结构，角色模板 = 权限

这是本项目最需要的一次概念拆分，建议直接采用《业务闭环设计 V1.0》第 8 节的结论：

| 模板类型 | 定义什么 | 不定义什么 | 谁维护 | 版本化 |
| --- | --- | --- | --- | --- |
| **项目结构模板** `project_template` | 阶段顺序、阶段门禁、任务蓝图、建议交付物、完成条件建议 | 权限、人员、真实任务、具体角色权限 | 平台超管（客服只读） | 发布后不可变，`version+1` |
| **角色治理模板** `role_template` | 角色集合、每个角色的权限点、菜单、数据范围、是否可自定义 | 阶段、任务、具体成员 | 平台超管 | 发布后不可变，`version+1` |
| **租户角色模板** `tenant_role_template` | 租户在平台开放范围内克隆/自定义的角色库 | 平台未开放的权限点、跨租户数据范围 | 租户 OWNER/ADMIN（配额内） | 可克隆、可停用 |
| **项目角色实例** `project_role` | 当前项目的角色、权限、菜单快照 | 跨项目复用、平台权限 | 项目负责人/ADMIN（模板范围内） | 随项目归档 |

**项目模板的 JSON 结构建议**：

```json
{
  "tmplCode": "SOFTWARE",
  "version": 2,
  "name": "软件研发项目",
  "description": "需求 → 设计 → 开发 → 测试 → 发布验收",
  "publishStatus": "PUBLISHED",
  "planScope": ["TEAM", "BUSINESS", "ENTERPRISE"],
  "defaultRoleTemplateCode": "PROJECT_BASE",
  "jobTags": ["产品", "前端", "后端", "测试", "运维"],
  "taskTypes": ["需求", "开发", "文档", "测试", "其他"],
  "phases": [
    {
      "code": "REQ", "name": "需求", "order": 1, "gate": "需求基线确认",
      "tasks": [
        {"code": "REQ_RESEARCH", "name": "需求调研", "deliverable": "调研纪要",
         "conditions": ["访谈记录齐全", "关键干系人确认"]}
      ]
    }
  ],
  "roleSlots": [
    {"slot": "LEAD", "roleTemplateCode": "PROJECT_LEAD", "required": true},
    {"slot": "MEMBER", "roleTemplateCode": "PROJECT_MEMBER", "required": true}
  ]
}
```

**注意**：`roleSlots` 只引用角色模板编码，**不内嵌权限/菜单**；模板里也不允许出现 `tenant_id`、成员、真实任务、`platform:*`/`team:*` 权限、价格/席位上限。权限与菜单由角色模板单独版本化，建项目时做“双快照”。

**发布校验**（必须代码化，不能靠人看）：
- 至少 1 个阶段；阶段 `order` 唯一且连续；
- 每个任务蓝图至少 1 条必选完成条件；
- 角色槽引用的 `roleTemplateCode` 必须存在且已发布；
- 角色模板的权限不能包含 `platform:*`；
- 每个角色至少 1 个权限；
- 发布快照写 `content_hash`，发布后不可原地改。

### 6.4 怎么确认角色/权限/菜单

不要用“角色管理页勾选一下”来确认，要用**三层确认 + 自动化验收**：

1. **权限目录确认**：先定一份 `permission` 目录（code/scope/type/group/name），平台/租户/项目共用；所有角色只能引用目录里的点，不能手写字符串；项目内**不得新增 perm_code**，只能从模板白名单里裁剪。
2. **角色模板确认**：1 套基础角色模板（PROJECT_LEAD/PROJECT_MEMBER/PROJECT_VIEWER）+ 行业扩展角色（测试负责人/开发成员等），每个角色给一张“能做什么/不能做什么”的矩阵；由产品、开发、测试三方签字。
3. **项目实例确认**：建项目时展示“将继承的阶段 + 角色槽 + 权限/菜单差异”，项目负责人确认后才生成快照；项目内裁剪只能减不能加（超出模板上限需平台超管）。
4. **自动化验收**：每个角色 10 条正/反用例（能建任务/不能验收自己/观察员不能评论/成员不能看账单/跨项目不能验收等），用 Testcontainers + MockMvc 跑；用例不过，模板不能发布。
5. **菜单确认**：菜单不是手写 8 项，而是“路由 + 权限码 + 端 + 角色可见性”的目录；团队菜单应由实际页面清单生成（15 页），项目菜单按项目上下文渲染；项目菜单只能改 `visible/sort`，不能新建路由。

### 6.5 数据模型改造（最小）

- `project_template` 增加 `content_json`、`publish_status`、`published_by`、`published_at`、`content_hash`、`plan_scope`、`changelog`、`source_version`；`(tmpl_code, version)` 唯一。
- 新增 `role_template`（code/version/name/permissions_json/menus_json/data_scope/status）与 `role_template_permission`/`role_template_menu`（或 JSON）。
- 新增 `tenant_role_template`（tenant_id/code/version/source_role_template_id/permissions_json/menus_json/status），唯一 `(tenant_id, code, version)`。
- 新增 `project_member`（project_id/member_id/join_status/joined_at）或在 `project_member_role` 上补“项目成员”状态；当前只有“角色绑定”，没有“加入/退出/无角色”的成员实体。
- `project` 增加 `role_policy_version`、`template_content_hash`。
- `project_role` 增加 `source_role_code`、`source_role_template_id`、`template_version`、`is_customized`；`project_role_permission` 引用全局 `permission_id`，不要每个项目复制一份权限点。
- `project_permission`/`project_menu` 改为“项目级可见性/裁剪覆盖”，不再作为权限目录的副本；否则每个项目 18 个权限点 × N 项目，模板升级永远对不齐。
- 菜单拆三张：`platform_menu`/`team_menu`/`project_menu`；当前只有 `platform_menu`/`project_menu`，团队菜单硬编码在 15 页 nav 里，无法按角色裁剪，也无法解释“团队菜单 8 项 vs 实际 15 页”。
- `template_role` 可以废弃，统一到 `role_template`；`template_role_permission/menu` 若保留，必须与 `role_template` 二选一，不能 README 有、SQL 没有。
- **模板种子要补 v1**：`init/02-seed-template.sql` 只有 SOFTWARE v2，没有 v1；版本对比/升级演示无法做“v1→v2”。

---

## 7. 页面原型数量是否足够、能否形成商业化体系

### 7.1 覆盖度

| 能力域 | 现有页面 | 覆盖判断 |
| --- | --- | --- |
| 登录/注册/开通 | login | 有，但注册/激活/2FA/找回密码是演示 |
| 团队协作主线 | team-admin 15 + pc 13 + mobile 15 | 覆盖较好，是项目最强部分 |
| 平台运营 | admin 10 + support 7 | 覆盖租户/订单/退款/工单，但缺模板/财务/经营/操作日志 |
| 商业客户旅程 | 无独立官网/定价/试用/结算 | 缺“从了解到购买”的完整路径 |
| 账单自助 | billing/pay 页 | 有展示，缺退款/发票/降级/取消/自动续费管理 |
| 治理/审计 | audit 页 | 有列表，缺导出/保留策略/登录日志/越权事件 |
| 帮助/知识库 | help + support kb | 有，但未与工单/客服助手打通 |

### 7.2 商业化最小页面集（还缺约 15–20 页）

**客户侧（Public）**：
1. 官网首页/价值主张
2. 定价页（4 档 + 年付 + 席位/用量计算器）
3. 注册/试用开通
4. 结算页（套餐/账期/席位/优惠券/发票信息）
5. 支付结果/失败/重试
6. 订阅管理（升级/降级/取消/自动续费）
7. 发票申请/列表/详情
8. 退款申请/进度
9. 法律条款/隐私政策/DPA

**平台侧**：
10. 项目模板管理（列表/编辑/发布/版本/差异）
11. 角色模板管理（与项目模板分离）
12. 经营分析/成本录入/利润
13. 操作日志（与审计分开视图）
14. 工单 SLA/超时/回访/CSAT
15. 租户生命周期/开通申请审批

**租户侧**：
16. 我的工单/授权审批
17. 角色模板库（跨项目复用）
18. 用量/配额/预警
19. 数据导出/注销
20. 通知偏好/渠道设置

### 7.3 判断

- **54 个交互页足够讲清“团队协作”这个故事**，在答辩/演示场景是加分项。
- **不足以形成商业化体系**：缺“获客 → 试用 → 购买 → 续费 → 退款 → 流失”的客户旅程，也缺“平台经营”的财务/成本/模板治理页面。
- **不要继续堆页面**。先把 5 条主链（身份、订阅权益、退款、模板/RBAC、客服工单）的数据模型和接口补上，再补页面；否则页面越多，口径越乱。

---

## 8. 开发文档是否齐全

### 8.1 已有的好东西

- V1.2 开发规划：定位、角色、流程 C01–C06、FN-01–FN-38、页面地图、技术架构、数据库、接口、分工、迭代、验收、风险，覆盖面广。
- `docs/api-design.md`：分层（认证/团队/项目/任务/计划/审批/工单/消息/平台/报表）、错误码、请求响应示例、三段式审批，质量高于一般学生项目。
- 41 张表的 DDL：唯一键、CHECK、乐观锁、幂等键、生成列等设计有意识。
- 17 个高保真原型：交互、演示数据、跨端一致性都不错。
- 《业务闭环设计 V1.0》：已经识别了模板/角色模板分离、订阅快照、双快照、退款公式、经营口径、日志一本账等关键问题，是项目里最有价值的一份文档。
- AGENTS + skills：工程约定、分包、POM、代码风格都有。

### 8.2 关键缺口

| 缺口 | 影响 |
| --- | --- |
| 多套基线（V1.2 / 闭环 V1.0 / scope V1.3 / README） | 开发不知道以哪个为准；数字互相矛盾 |
| 没有 OpenAPI 文件 | “契约先行”停留在 Markdown；无法生成 mock/客户端/合同测试 |
| 没有权限目录 | 13/18/34/27/40 无法对齐；角色配置与接口校验必错 |
| 没有模板 JSON Schema | 模板内容无法校验/版本化/差异应用 |
| 没有状态机规格 | 订单 7/9 态、任务 6 态、退款 7 态、租户生命周期 4/6 态，开发各写各的 |
| 没有测试计划/用例 | 只有 10 条 AC，且是高层描述；越权 12 条、状态机 10 条、MQ 6 条没有具体用例 |
| 没有部署/CI/迁移 | 没有 Docker Compose、Dockerfile、Flyway、migration SQL、Nginx、CI |
| 没有非功能/安全/合规 | 性能只有“100 任务 <2s、50 并发”；无安全威胁模型、隐私、等保、数据出境 |
| 没有运营/商业文档 | 定价策略、退款政策、SLA、合同/发票/税率、客户成功 |
| 没有数据字典 | 只有 SQL COMMENT；字段级口径、枚举、脱敏规则未成表 |
| 没有 ADR/决策记录 | 角色/模板/计费的关键决策没有“为什么”，后续反复推翻 |

### 8.3 建议的文档体系（最小）

```
docs/
├── 00-baseline/TeamCollab-开发规划-V1.3.html      # 唯一基线（合并 V1.2 + 闭环 V1.0）
├── 01-contracts/openapi.yaml                       # 唯一接口契约（含错误码/示例）
├── 02-catalog/permissions.csv                      # 权限目录（code/scope/type/group）
├── 03-schema/template.schema.json                  # 项目模板/角色模板 JSON Schema
├── 04-state-machines.md                            # 订单/退款/任务/租户/工单状态机
├── 05-test-plan.md                                 # 用例（越权/状态机/幂等/并发/性能）
├── 06-runbook.md                                   # 部署/备份/回滚/告警
├── 07-adr/                                         # 架构决策记录
└── 08-reviews/                                     # 本报告等审查意见（非基线）
```

**原则**：一个事实只有一个权威源；其他文档引用它，不复制数字。

---

## 9. 尚未发现/未说明的 35 个问题

### 9.1 身份与租户（最严重）

1. **没有全局 `user` 表**：`tenant_member` 同时是“账号”和“成员”，存 email/password/team_role。同一人加入两个团队，要么重复注册，要么无法登录；`/api/auth/teams` 返回“我加入的团队”在数据上无法 join。
2. **平台账号与租户账号完全两套**：没有统一身份，SSO/企业微信/扫码登录无法扩展；平台客服代操作也无法审计到“同一自然人”。
3. **租户生命周期与计费状态混在一个 `status` 字段**：`tenant.status` 有 PENDING/ACTIVE/TRIAL/WARNING/SUSPENDED，`lifecycle` 是 1–4；没有 APPLIED/PROVISIONED/CLOSED，没有 PAST_DUE，没有状态历史。
4. **没有 `tenant_apply`**：自助申请/客服代建/审批没有承载表；`admin.html` 有申请列表，数据库没有。
5. **软删除与唯一键冲突**：`tenant_member` 唯一 `(tenant_id,email)` + `is_deleted`，移除后重新邀请同一邮箱会撞唯一键；需要“逻辑删除 + 唯一键包含删除标记”或归档表。

### 9.2 数据模型

6. **`project` 缺 goal/start_date/end_date/description/project_code**：V1.2 硬规则“goal 必填 20–500 字”无法落库；原型项目详情的起止、PRJ 编号无字段。
7. **`project_phase` 缺负责人/验收状态/门禁字段**：阶段负责人、串行门禁、阶段验收无法落库；`phase_acceptance` 仍是待建。
8. **`task` 缺预估工时/实际工时/阻塞原因/标签/完成时间**：任务详情、周计划、日计划展示的工时/阻塞/标签无字段；`BLOCKED` 状态也不在枚举里。
9. **`daily_plan` 缺计划工时/实际工时/状态**：只有 content/report，无法算“计划 7.5h/已登记 5h/完成度 67%”；`week_plan` 也缺计划工时/容量。
10. **`notification` 缺渠道/模板/发送状态/重试**：只有站内信；邮件/短信/微信推送、通知偏好、失败重试无模型。
11. **`invoice`/`refund_order`/`payment_notify` 字段不足**：见 4.5/4.6；发票无号码/税率/红冲/原票关联，退款无发票关联/原因码/重试/快照引用，支付回调无金额/处理状态/失败原因；没有 `channel_bill`/`recon_diff`。
12. **`support_ticket` 缺 SLA/CSAT/升级/关联订单**：无法做“4 小时未响应升级”“服务满意度”“账单工单带出订单”。
13. **`tenant_audit_log` 字段不足**：没有 `log_type`、`result`、`before/after`、`trace_id`；平台审计/登录日志/操作日志三套没有统一账本。
14. **没有 `outbox_event`/`idempotency` 表**：README 说“生产端 outbox 保证一致性”，但没有表；支付/退款幂等只靠渠道流水唯一键，业务侧重复提交无兜底。
15. **没有 `tenant_subscription`/`tenant_usage_snapshot`/`platform_cost_record`**：权益、用量、成本三块都没有承载。

**补充（权限模型）**：`project_permission` 允许每个项目新增任意 `perm_code`，没有“只能引用平台权限目录”的约束；`@RequirePerm` 无法判断“这个码是否合法”，项目负责人理论上可以自造 `billing:pay` 之类的码。另：只有 `project_member_role`，没有“项目成员”实体，无法表达“已加入项目但暂无角色/已退出项目”。

### 9.3 并发与一致性

16. **席位并发**：`tenant.seat_used` 是普通字段，邀请接受时“校验席位 + 递增”没有版本号/行锁/唯一约束，最后两个邀请可能同时成功超卖。
17. **`daily_plan` 没有 `(member_id, plan_date)` 唯一键**：同一人同一天可插多条；`week_plan` 也没有 `(member_id, week_start, project_id)` 唯一键。
18. **权限缓存失效没有版本号**：角色/菜单变更后，Redis 权限缓存如何失效、三端如何同步，没有设计；`tc:cache:perm` 没有版本键。
19. **MQ 消费幂等只靠 `event_id+receiver_id`**：通知可以，但退款/权益/订单事件没有消费幂等表；DLQ/重试/死信处理没有拓扑。**同一订单的进行中退款也没有唯一约束**，并发可发起两笔。

**补充（配置层）**：`application.yml` 的 `ignore-tables` 列了不存在的 `platform_audit_log`，却漏了 `platform_permission`、`platform_admin_role`、`platform_role_permission`、`platform_role_menu`、`payment_notify`、`refund_order`、`refund_notify`、`template_role`；一旦租户拦截器按此白名单运行，平台表会被拼 `tenant_id` 而报错。

### 9.4 安全与合规

20. **安全底座缺失**：`JWT_SECRET` 默认 `change-me-in-production`；无密码策略、无登录限流、无 2FA 实现、无登录日志、无 CORS/CSRF/安全头、无文件上传扫描/签名 URL、无密钥管理；多租户越权测试只有 12 条文字，没有自动化。
21. **合规缺失**：PIPL/隐私政策/用户协议/DPA、数据导出与删除、审计保留与归档、聊天内容审核、未成年人保护、发票税务合规，均未提及。
22. **可观测性/运维缺失**：无 Trace/Metrics/日志采集、无 SLO/告警、无备份恢复/DR、无容量规划、无灰度/回滚；`Docker Compose` 只在文档里，仓库没有 compose 文件。
23. **交付链缺失**：无 CI、无 Flyway migration、无 OpenAPI lint、无 Testcontainers 用例、无代码扫描/依赖扫描。

### 9.5 商业化

24. **客户旅程缺失**：没有官网/定价/试用/结算/取消/降级/自动续费管理；没有发票/退款自助；没有客户门户。
25. **收入确认/对账缺失**：GMV/MRR/递延收入/净收入/毛利/净利只有文案，没有成本表、没有对账任务、没有红字凭证。
26. **套餐权益无法执行**：存储/API/项目数/自定义角色上限没有校验点；`feature_json` 不存在；Business 宣称的 API/Webhook 没有页面/表/接口。
27. **优惠券/促销缺失**：无表、无 API、无防超发、无退款处理；PC 结算页只有一个硬编码 `TEAM100` 的输入框，移动端/团队后台没有入口。
28. **SLA/支持分级缺失**：没有工单 SLA、没有客户健康分、没有续费预警任务、没有客户成功视图。
29. **合同/税务缺失**：没有合同价/账期/税率/含税价/发票类型（普票/专票）字段；Enterprise 的“合同价”无法落库。

### 9.6 产品与体验

30. **没有空/错/载/权限不足四态规范**：AGENTS 要求四态，但原型只有成功态；没有统一错误码页面。
31. **没有国际化/时区/多语言**：团队设置有时区，`tenant` 没有 `timezone`；日期/金额格式硬编码。
32. **没有无障碍/键盘/对比度**：高保真原型以视觉为主，未考虑 a11y。
33. **没有导入/导出/搜索**：成员批量导入只有 UI；任务/项目搜索只有全局搜索 toast；数据导出无任务/无格式。
34. **没有移动端推送/微信集成细节**：小程序登录、订阅消息、模板消息、UnionID 绑定均未设计。
35. **没有 API 开放平台**：Business 宣称 API/Webhook，但没有 API Key/Scope/限流/签名/重放保护/开发者文档。

> 这些不是“都要做”，而是“必须知道不做”。建议在 V1.3 里加一节“明确不做 + 何时做 + 触发条件”，避免评审时被问倒。

---

## 10. 市场对标与“不要重复造轮子”

### 10.1 六个领域的成熟方案

| 领域 | 成熟方案 | 它们解决的核心问题 | 对本项目的启示 |
| --- | --- | --- | --- |
| 多租户身份/组织 | Auth0 Organizations、WorkOS、Keycloak | 全局用户 + 组织成员关系 + 组织内角色；一人可属多个组织 | 必须有 `sys_user` + `tenant_member` 两层；不要把账号塞进成员表 |
| RBAC/项目角色 | Jira Permission Schemes + Project Roles、Casbin、OpenFGA | 全局权限目录 + 权限方案 + 项目角色成员；项目角色可委派管理 | 不要为每个项目复制一份权限点；用“全局目录 + 项目角色授权” |
| 订阅计费/权益 | Stripe Billing、Chargebee、Lago | 订阅状态机、试用、按比例计费、催收、权益/功能开关、客户门户 | 必须有 `tenant_subscription` 快照 + 权益服务；不要用 `tenant.plan_code` 直接当权益 |
| 支付/退款/发票 | 微信支付/支付宝、Stripe Tax/Credit Notes | 回调验签、幂等、退款、信用票据/红冲、税务 | 支付适配器 + 回调幂等 + 发票红冲；不要自研税控 |
| 客服工单/SLA | Zendesk、Intercom、Freshdesk | 工单状态机、SLA、分派、CSAT、知识库、角色 | 工单不是“留言板”，要有 SLA/升级/满意度/关联单据 |
| 项目模板 | Jira 项目模板、Asana 模板、monday.com | 结构模板（阶段/任务）与权限方案分离；模板可复用/版本化 | 项目模板只定义结构；角色权限用独立模板/方案 |

### 10.2 买 vs 造（按 6 周、3 全栈、Demo 优先）

| 能力 | 建议 | 理由 | 代价 |
| --- | --- | --- | --- |
| 登录/SSO/2FA | **Demo 不引 Auth0/Keycloak**：Spring Security + JJWT + TOTP 库；企业 SSO 生产再评估 WorkOS/Auth0 | 自研加密/找回密码/2FA/SSO 风险高；Demo 无 SSO 客户，多一个服务就是多一份运维 | 邀请/找回密码/会话管理自写，约 3–4 人日 |
| RBAC | **自研数据模型 + Spring Security 方法注解 + 权限码**；不引 Casbin/OpenFGA | 项目级角色/权限/菜单是差异化；多引一套策略模型要双写管理台 | 数据范围靠代码，12 条越权用例兜底 |
| 订阅计费 | **V1 自研轻量状态机 + Mock 支付适配器；商业化再评估 Stripe/Chargebee/Lago** | 四档套餐 + 订单 + 快照 + 退款双人足够 Demo；真实计费的税费/催收/对账极复杂 | 国内支付只做沙箱；自动续费/发票/对账先砍 |
| 支付回调 | **自研薄适配层 + 官方 SDK** | 验签/幂等/查单必须自己控，但不要自研支付协议 | 每个渠道一个 adapter |
| 发票/税务 | **不自研税控**：开票状态 + PDF 模板；生产接合规供应商 | 税控/电子发票合规门槛高 | V1 只做申请/状态/红冲记录 |
| IM/群聊 | **Demo 先做通知 + 评论/@，群聊接腾讯云 IM/Mattermost，不自研** | WebSocket + Mongo + 未读 + 多端同步是 2–3 人月，6 周做不完 | 引入 SDK/云服务；或把群聊降为 P1 |
| 文件/附件 | **MinIO/OSS SDK + x-file-storage + ClamAV** | 存储/签名 URL/病毒扫描/缩略图不要自研 | 一个对象存储依赖 |
| 工作流/审批 | **简单状态机**（枚举 + 迁移表 + 守卫）；不要上 Camunda | 本项目只有项目申请/延期/退款三类审批，状态机足够 | 自研 3 张审批表 + 统一审批接口 |
| 搜索 | **MySQL 全文/LIKE 先做；ES 后置** | 数据量不到千万，ES 是过度设计 | 保留 `tc_task_*` 索引设计即可 |
| 邮件/短信 | **用云服务**（阿里云 SES/SMS、Resend） | 自建 SMTP 送达率/退信/模板管理麻烦 | 一个 provider + 模板表 |
| 可观测性 | **OpenTelemetry + Prometheus/Grafana** | 自研日志/监控平台无意义 | 加依赖/配置 |
| API 契约 | **OpenAPI + Scalar/Redoc** | Markdown 无法生成 mock/客户端/合同测试 | 先写 `openapi.yaml` |
| 测试 | **Testcontainers + MockMvc** | 多租户/状态机/回调必须集成测试 | Docker 环境 |

**最小依赖清单（不引微服务）**

| 层 | P0（M0 就装） | P1（有对应页面再加） | P2（可砍） |
| --- | --- | --- | --- |
| 后端 | springdoc-openapi、Flyway | MinIO SDK/x-file-storage、jsoup、MapStruct、Testcontainers、EasyExcel、spring-boot-starter-mail | java-totp + zxing、微信/支付宝官方 Java SDK（仅沙箱验签） |
| 前端 | @vueuse/core、dayjs、pinia-plugin-persistedstate、unplugin-auto-import、unplugin-vue-components、ESLint/Prettier | ECharts/vue-echarts、TipTap 或 wangEditor + DOMPurify、qrcode、vitest | @stomp/stompjs 或 SSE 封装 |

### 10.3 正在“重复造轮子”的 5 件事

1. **自研 IM**：Mongo 会话/消息/未读/WS/多端同步，6 周内做不完，且不是差异化。建议用 SDK 或降级为 REST 轮询。
2. **自研计费引擎**：订单/退款/权益/发票/对账/税费全自研，规则多、易错。建议 Demo 只做“订单 + 支付回调 + 权益快照 + 退款双人”，商业化接 Stripe/Chargebee/Lago。
3. **自研 2FA/SSO/登录风控**：Demo 用 Spring Security + JJWT + TOTP 库，不引 Auth0/Keycloak；企业 SSO 生产再评估 WorkOS/Auth0。
4. **自研文件上传/预览/病毒扫描**：用 MinIO/OSS SDK + ClamAV。
5. **自研模板/工作流引擎**：项目模板用 JSON Schema + 版本化；审批用简单状态机；不要做通用工作流平台。

### 10.4 建议的 ADR（架构决策记录）

- ADR-001：全局用户 vs 租户内账号（选择全局用户 + 成员关系）
- ADR-002：权限目录 + 项目角色授权 vs 每项目复制权限点（选择全局目录）
- ADR-003：项目结构模板与角色治理模板分离（选择分离 + 双快照）
- ADR-004：订阅权益快照 + 支付回调驱动（选择 `tenant_subscription`）
- ADR-005：自研计费 vs 采购计费引擎（V1 自研最小闭环，商业化评估 Stripe/Chargebee/Lago）
- ADR-006：认证与 2FA（Spring Security + JJWT + TOTP 库，不自研 SSO）
- ADR-007：IM 自研 vs SDK（选择 SDK 或降级）
- ADR-008：日志一本账两视图（操作/审计/登录同源）

### 10.5 参考文档（官方）

- Auth0 Organizations（一人可属多个组织、组织内角色）：https://auth0.com/docs/manage-users/organizations
- Jira Permission Schemes（全局权限方案 + 项目角色）：https://support.atlassian.com/jira-cloud-administration/docs/what-are-permission-schemes-in-jira/
- Jira Project Roles（项目角色与委派管理）：https://support.atlassian.com/jira-cloud-administration/docs/manage-project-roles/
- Stripe Billing / Subscription（订阅状态机）：https://docs.stripe.com/billing
- Stripe Webhooks（幂等与事件处理）：https://docs.stripe.com/webhooks
- Stripe Tax / Credit Notes（退款与红冲）：https://docs.stripe.com/tax/invoicing/refunds
- Chargebee Entitlements（套餐/附加项 → 功能权益）：https://www.chargebee.com/docs/billing/2.0/entitlements/managing-product-entitlements
- Zendesk SLA Policies（按优先级/客户设 SLA）：https://support.zendesk.com/hc/en-us/articles/5600997516058-About-SLA-policies-and-how-they-work
- Zendesk Custom Agent Roles（客服角色）：https://developer.zendesk.com/api-reference/ticketing/account-configuration/custom_roles/

---

## 11. 修复路线图与验收

### 11.0 需要拍板的 6 件事（建议直接给结论）

| # | 决策 | 建议 | 影响 |
| --- | --- | --- | --- |
| 1 | 租户业务正文是否对平台完全隔离 | **是**。平台只看元数据/订阅；排障走“租户授权 + 24h + 审计” | 决定 `support_grant` 与平台接口的可见字段 |
| 2 | 超管是否保留全部能力但不日常介入 | **是**。能力并集 + 职责兜底；不设第二个超管 | 决定平台权限目录与转让流程 |
| 3 | 平台侧是否两角色最小配置 | **V1 是**（超管+客服）；财务/审计/运维只预留权限码，不建角色 | 决定 seed、菜单、客服边界 |
| 4 | 退款是否客服初审 + 超管终审双人 | **是**；再加“初审≠终审”数据库约束 | 决定 `refund_order` 字段/状态机 |
| 5 | 一期是否只做核心业务 + 开通支付 | **是，且再砍**：软件模板 1 个 + 空白模板 1 个；群聊/行业模板/自动续费/发票税控延后 | 决定 6 周能否交付 |
| 6 | 套餐与定价是否沿用 4 档 | **是**；补 `seat_price/feature_json/plan_version`；V1 不做券叠加/多币种/合同价 | 决定计费表与收银台 |

> 这 6 条建议来自 `prototype/scope.html` 的“待确认决策”，本报告给出倾向性答案；拍板后应写进 V1.3 的“决策记录”，不再反复。

### 11.1 P0：本周必须做（不写代码，先定口径）

1. **定唯一基线**：以《业务闭环设计 V1.0》为主体，合并 V1.2 的技术章节，发布 V1.3；V1.2/scope/README 全部改为引用，不再复制数字。
2. **定角色口径**：团队 3 身份（OWNER/ADMIN/MEMBER）；项目角色独立；平台 V1 两角色；写进 AGENTS、schema、原型、接口四处。
3. **定权限目录**：输出 `permissions.csv`，平台/租户/项目分 scope；数量由目录推导，不再写 34/27/18/40。
4. **定模板边界**：项目结构模板 vs 角色治理模板；V1 只做 2 个结构模板；6 个行业模板降级为占位或删除。
5. **定计费最小闭环**：套餐字段、订阅快照、订单状态、退款状态、发票状态、券状态；先画状态机，再写表。
6. **定客服/授权边界**：客服可维护结构模板、不可维护角色模板；授权走“申请-审批-限时-回收”。

**7 天落地排法（建议）**

| 天 | 产出 | 主责 | 配合 |
| --- | --- | --- | --- |
| D1 | V1.3 目录 + 6 个决策签字 + 口径冲突表清零 | 文档/产品 | 全员 |
| D2 | `permissions.csv`（平台/团队/项目三 scope）+ 角色矩阵 | 开发 A | 测试 |
| D3 | 计费/退款/订阅/工单状态机 + `tenant_subscription` 草案 | 开发 C | 开发 B |
| D4 | 项目模板/角色模板 JSON Schema + 双快照/差异规则 | 开发 B | 开发 A |
| D5 | `openapi.yaml` 骨架（认证/团队/项目/任务/计费/退款） | 开发 A/C | 前端 |
| D6 | 30 条验收用例 + 越权 12 条清单 | 测试 | 全员 |
| D7 | 评审 V1.3 + 冻结本周范围 + 开 issue | 全员 | 文档 |

### 11.2 P1：1–2 周（数据与契约）

1. 数据库迁移 V1：`sys_user`、`tenant_member.user_id`、`tenant_subscription`、`tenant_usage_snapshot`、`tenant_role_template`、`project_member`、`project_template.content_json`、`order_event`、`refund_event`、`coupon`、`coupon_redemption`、`channel_bill`、`recon_diff`、`operation_log`、`outbox_event`、`tenant_apply`。
2. 补字段：`project.goal/start_date/end_date/project_code`、`task.estimate_hours/actual_hours/blocked_reason`、`daily_plan.planned_hours/actual_hours/status`、`invoice`/`refund`/`support_ticket` 字段。
3. 写 `openapi.yaml`：认证、团队、项目、任务、计划、模板、RBAC、计费、退款、发票、券、工单、授权、通知、报表。
4. 写 5 个状态机 + 权限矩阵 + 模板 JSON Schema。
5. 写 30 条测试用例：越权 12、状态机 8、幂等/并发 5、金额 5。

### 11.3 P2：3–4 周（实现与收口）

1. 后端：auth/tenant/project/task/plan/rbac/billing/support 八个模块先做；chat 用 SDK 或后置。
2. 前端：先做团队后台 + PC 工作台 + 平台后台三条线；移动端后置。
3. 计费沙箱：下单 → 支付回调（mock 渠道）→ 权益快照 → 退款双人 → 权益回收 → 发票状态。
4. 模板：发布/版本/差异/项目双快照。
5. 客服：工单 SLA/授权审批/我的工单。
6. 运维：Docker Compose、Flyway、CI、Testcontainers、Prometheus/Grafana 最小集。

### 11.4 取舍建议（6 周内必须砍）

- **砍 4 个行业模板**：只留软件 + 空白；答辩用“模板可扩展”讲，不用 6 个空壳。
- **砍自研 IM**：用 SDK 或 REST 轮询；群聊不是核心差异化。
- **砍复杂计费**：不做真实资金/税控/多币种/优惠券叠加；做沙箱 + 权益快照 + 退款双人即可。
- **砍移动端治理页**：小程序只做执行（工作台/任务/计划/通知/账单），治理回 PC。
- **砍 6 个平台角色**：V1 只做超管 + 客服；财务/审计/运维用权限码预留，不建角色。

### 11.5 验收清单（20 条，可判定）

| # | 验收项 | 通过标准 |
| --- | --- | --- |
| 1 | 多团队身份 | 同一邮箱可加入 2 个团队，登录后可选团队，数据不串 |
| 2 | 团队唯一 OWNER | 第二个 OWNER 被数据库/接口拒绝 |
| 3 | 平台唯一超管 | 第二个超管账号绑定被拒绝 |
| 4 | 角色口径 | 团队身份只有 3 个；观察员只能是项目角色 |
| 5 | 权限目录 | 所有角色权限码来自 `permissions.csv`，无硬编码 |
| 6 | 模板发布 | 缺阶段/缺完成条件/含 `platform:*` 的模板发布被拒 |
| 7 | 模板升级 | 已自定义项目升级后原阶段/角色保留，差异可查 |
| 8 | 项目双快照 | `template_version` + `role_policy_version` 均落库 |
| 9 | 下单金额 | 前端篡改金额，服务端按套餐/席位/券重算并拒绝异常 |
| 10 | 支付幂等 | 同一 `trade_no` 回调 10 次，权益只发 1 次 |
| 11 | 权益生效 | 支付成功写 `tenant_subscription`，配额立即生效 |
| 12 | 退款双人 | 申请人=初审人或初审人=终审人时拒绝 |
| 13 | 退款权益 | 退款成功降级/缩期/释放席位，超额成员不可再邀 |
| 14 | 券核销 | 并发 100 次核销不超发；退款券不退 |
| 15 | 发票红冲 | 已开票退款先生成红字发票，再退款 |
| 16 | 工单 SLA | 超时自动升级/提醒；租户可看进度 |
| 17 | 授权审批 | 客服申请 → 租户审批 → 24h 只读 → 到期回收 |
| 18 | 审计一本账 | 操作/审计/登录同源；导出带水印；不可改删 |
| 19 | 越权 | 跨租户/跨项目/组员调管理员接口全部 403 + 审计 |
| 20 | 可部署 | `docker compose up` 一键起 MySQL/Redis/MQ/后端/前端；迁移可重复执行 |

---

## 12. 最终判断

### 12.1 做对了什么

- 业务叙事清晰：平台/租户/项目三层域、三条硬边界、任务“提交≠验收”、不可自验、退款双人复核、客服不读正文，这些理念是对的，也是很多同类项目缺的。
- 原型质量高：54 个交互页、跨端演示数据一致、关键流程有成功态/退回态，作为答辩材料是优秀的。
- 有自我纠偏能力：《业务闭环设计 V1.0》已经识别了模板/角色模板、订阅快照、退款公式、经营口径等关键问题；`modules.html` 甚至主动标注了“Enterprise 席位 30/50、权限 27/18 口径需统一”。这说明团队知道问题在哪，缺的是“拍板 + 落库 + 收口”。

### 12.2 没做到什么

- **身份**：没有全局用户，多团队/多租户身份不成立。
- **钱**：没有订阅快照，订单/退款/发票/券只有页面，没有状态与权益闭环。
- **权限**：没有权限目录/角色模板/模板内容，项目级 RBAC 无法落地。
- **服务**：工单没有 SLA，授权没有租户审批，客服链断在最后一公里。
- **证据**：没有 OpenAPI、没有测试用例、没有迁移、没有 CI/Docker，无法验收。

### 12.3 一句话建议

**不要再加页面，先把“身份、订阅权益、模板/RBAC、退款/发票/券、客服工单”五件事的数据模型和契约钉死；用 V1.3 一份基线替代现在的五套说法；6 周内只做“软件项目 1 个模板 + 2 个平台角色 + 3 个团队身份 + 沙箱计费 + 双人退款”，其余全部延后。**

---

## 附录 A：41 张表与文档口径对照

| 域 | 实际表数 | 表 | V1.2 口径 | 差异 |
| --- | --- | --- | --- | --- |
| 平台 | 13 | platform_admin/role/permission/menu、admin_role/role_permission/role_menu、package_plan、subscription_order、payment_notify、refund_order、refund_notify、invoice | 11 | 少算 refund_order/refund_notify |
| 租户 | 2 | tenant、tenant_member | 2 | 一致 |
| 项目/RBAC | 10 | project、project_apply、project_template、template_role、project_role、project_permission、project_menu、project_role_permission、project_role_menu、project_member_role | 9 | 少算 project_apply |
| 业务 | 9 | project_phase、task、task_collaborator、task_condition、week_plan、daily_plan、task_comment、notification、tenant_audit_log | 8 | 少算 task_collaborator |
| 协作/客服 | 7 | tenant_invite、task_delay_apply、support_ticket、support_ticket_reply、support_grant、attachment、task_event | 未列 | V1.2 整章缺失 05 域 |
| **合计** | **41** |  | **30 + 14 待建** | 设计页/README 已按 41 更新，V1.2/modules 仍旧 30 |

## 附录 B：接口缺口（相对 41 表与原型）

| 能力 | 现有契约 | 缺口 |
| --- | --- | --- |
| 认证 | login/logout/refresh/me/teams/password | 2FA、微信/企业微信、找回密码、切换团队 |
| 团队 | 创建/详情/成员/邀请/接受/重发/改角色/移除/转让 | 团队设置、初始化、席位增购、解散、数据导出 |
| 项目 | 模板列表/创建/详情/编辑/结项/归档/阶段 | 项目申请审批、模板应用/差异、项目成员/岗位标签、项目角色/权限/菜单 CRUD |
| 任务 | 创建/详情/编辑/指派/提交/验收/退回/重开/阻塞/评论 | 任务列表/看板筛选、附件、子任务、标签、工时 |
| 计划 | 周计划创建/排任务/发布/日计划生成/提交/解锁 | 周计划列表/详情、日计划列表、容量/冲突、补填 |
| 计费 | `POST /api/billing/orders`（仅提及）、`POST /api/billing/refunds` | 订单查询/关闭/续费/升级/降级/增购、支付回调、退款拒绝/执行/回调、发票申请/开具/红冲、券校验/核销、订阅查询/权益校验 |
| 平台 | 管理员/角色权限/租户/停用/套餐/订单/退款初审终审/审计 | 租户开通/激活/初始化/代初始化、模板 CRUD/发布/克隆/差异、经营分析/成本、操作日志、工单/公告 |
| 客服 | 工单 CRUD/分派/回复/解决/关闭、授权申请/撤销 | 授权审批、我的工单、SLA/升级/回访/CSAT、公告/知识库 |
| 消息 | 会话/消息/已读/WS、通知/SSE | 消息撤回/搜索/群公告/成员管理、推送渠道 |
| 报表 | 工作台/项目概览/成员负载/逾期 | 平台经营/租户健康/成本/对账 |

## 附录 C：本报告引用的关键文件

- [README.md](../README.md)
- [AGENTS.md](../AGENTS.md)
- [开发规划 V1.2](TeamCollab-开发规划-V1.2.html)
- [业务闭环设计 V1.0](TeamCollab-业务闭环设计-V1.0.html)
- [接口设计](api-design.md)
- [数据库 README](../database/README.md)
- [平台域 DDL](../database/schema/01-platform.sql)
- [租户域 DDL](../database/schema/02-tenant.sql)
- [项目/RBAC DDL](../database/schema/03-project-rbac.sql)
- [业务域 DDL](../database/schema/04-business.sql)
- [协作/客服 DDL](../database/schema/05-collaboration.sql)
- [平台种子数据](../database/init/01-seed-platform.sql)
- [模板种子数据](../database/init/02-seed-template.sql)
- [平台后台原型](../prototype/admin.html)
- [团队后台原型](../prototype/team-admin.html)
- [PC 成员端原型](../prototype/pc.html)
- [小程序原型](../prototype/mobile.html)
- [客服工作台原型](../prototype/support.html)
- [业务决策与 CRUD 矩阵](../prototype/rules.html)
- [平台角色说明](../prototype/roles.html)
- [成员实例台账](../prototype/members.html)
- [业务模块分析](../prototype/modules.html)
- [数据库设计页](../prototype/design.html)

## 附录 D：口径冲突速查（评审时优先拍板）

| 冲突 | 说法 A | 说法 B | 建议 |
| --- | --- | --- | --- |
| 表数量 | V1.2/modules：30 | README/design：41；闭环 V1.0：46 | 以 41 为现状；V1.3 修订包目标 61，V1.2 更新 |
| 团队身份 | AGENTS/rules/members：2 | V1.2：4；admin/team-admin：5 | 3（OWNER/ADMIN/MEMBER） |
| 平台角色 | README/roles/admin：2 | AGENTS/FN-06：6 | V1 2 个，权限码预留 6 类 |
| 平台权限 | seed 13 / admin 18 / docs 34 |  | 以 `permissions.csv` 为准，V1 约 30–40 |
| 租户权限 | 18 / 27 / 40 |  | 以目录为准，不写死 |
| 订单状态 | DB 7 | admin 9 | 7 + 发票独立 4 态 |
| 模板数量 | 6 | 闭环 V1.0：V1 只做软件 | 2（软件+空白），其余占位/延后 |
| 模板是否绑权限 | V1.2：不绑定 | C03/README：继承权限 | 结构模板不绑；角色模板单独绑 |
| API 前缀 | `/api` | 闭环 V1.0：`/api/v1` | 统一 `/api`，版本放 header 或 `/api/v1` 二选一 |
| 页面数 | README：51 | 实际 54 + 7 | 以实际页面清单为准，更新 README |

---

> 本报告不替代任何现有基线；建议评审后把结论并入 V1.3，并将本报告归档到 `docs/reviews/`。
