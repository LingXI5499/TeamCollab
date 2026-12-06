# 三人并行开发：总览

> 三份清单各管一条线，本文件说明**为什么这样分、谁先做什么、怎么不打架**。
> 依据：`AGENTS.md` 零、1.4–1.9、`docs/engineering-skeleton.md`、`docs/api-design.md`。

| 线 | 负责人 | 后端独占模块 | 前端独占目录 | 任务数 | 涉及页面 | 文档 |
| --- | --- | --- | --- | --- | --- | --- |
| 线 1 平台与权限 | 开发 A | `auth` `rbac` `platform` `dict` | `views/auth` `views/platform` | 13 | 11 | [line1](line1-platform-rbac.md) ｜ [下发提示词](prompt-line1.md) |
| 线 2 交付主线 | 开发 B | `tenant` `project` `taskmodule` `plan` `comment` `stats` | `views/{team,project,task,plan,workbench}` | 13 | 12 | [line2](line2-delivery-core.md) ｜ [下发提示词](prompt-line2.md) |
| 线 3 商业与协作 | 开发 C | `billing` `support` `chat` `file` `doc` `audit` `notification` | `views/{billing,support,chat,file,doc}` | 21（主干 15 + 细分 6） | 17 | [line3](line3-billing-collab.md) ｜ [下发提示词](prompt-line3.md) |

> **一个模块占四处**：`controller/{模块}/`、`service/{模块}/`（含 `impl`）、`mapper/{模块}/`、`resources/mapper/{模块}/`。
> 包结构是**先分层、再分模块**，不是先分模块——详见 `AGENTS.md` 零 与 1.4。

## 一、为什么按这三条线分

三条原则，优先级从高到低：

**1. 文件不重叠。** 一个文件只归一条线所有。这是"互不干扰"的硬前提，比"任务量均衡"更重要——两个人同时改一个 Service，冲突成本远高于任务多几条。

**2. 依赖方向单行。** 线 1 提供地基（认证、权限、会话），线 2 和线 3 都依赖它；线 2 与线 3 之间只通过 `Service` 接口调用，无循环依赖。

```
        线 1（auth / rbac / platform）
              ↓ 提供 token、权限码、租户上下文
    ┌─────────┴─────────┐
  线 2（交付主线）    线 3（商业与协作）
   项目/任务/计划      订单/工单/群聊/文件/文档
    └──── 通过 Service 接口单向调用 ────┘
```

**3. 业务内聚。** 一条线内的表与接口天然一起变：改 `task` 状态机不会牵动 `refund_order`，改退款三段审批不会动任务表。跨线改动少，才敢并行。

## 二、阶段 0：必须先做完，再并行

三线同时开工的前提是"地基已经铺好"。阶段 0 拆成两半，**后端由线 1 主刀，前端也必须一起做完**——否则三个人会各自写一套 axios 与路由。

### 0A 后端公共（线 1 负责，其他人等）

- [ ] `common` 八个包：`Result`/`PageResult`、`ResultCode`、异常类、`UserContext`/`TenantContext`、`JwtUtil`、`IdGenerator`（雪花）、`LongToStringSerializer`
- [ ] `config`：`SecurityConfig`、`MybatisPlusConfig`（租户拦截 + 分页 `maxLimit=100`）、`WebMvcConfig`（CORS）、`RabbitConfig`（exchange/queue/binding 声明）
- [ ] `interceptor`：`JwtAuthenticationFilter`、`TenantHeaderInterceptor`
- [ ] `handler`：`GlobalExceptionHandler`（400/401/403/404/409/429/500）
- [ ] `aspect`：`@RequirePerm` + 切面、`@AuditLog`
- [ ] `job`：`OutboxRelayJob`（扫表投递，500ms）
- [ ] `listener`：消费基类（反序列化 + 幂等校验）
- [ ] 数据库 81 张表建好，`02-verify.sql` 75 项全 PASS

### 0B 前端公共（线 1 负责，其他人等）——原清单漏了这一块

| 文件 | 内容 | 为什么必须统一 |
| --- | --- | --- |
| `api/http.ts` | axios 实例、`Authorization` 注入、统一错误处理、`401` 跳登录 | 三个人各写一份会导致错误提示与刷新逻辑不一致 |
| `api/http.ts` | **`401` 自动刷新**：用 refresh token 换新 access，失败才踢出 | 刷新逻辑只能有一份，否则并发请求会互相踩 |
| `api/index.ts` | 按模块导出 API 函数，路径与 `api-design.md` 一一对应 | 避免各处硬编码 URL |
| `router/index.ts` | 路由骨架 + 按模块拆分 + **路由守卫**（未登录跳登录、无权限跳 403） | 路由冲突是并行开发最常见的合并难题 |
| `router/guards.ts` | `meta.perm` 校验，调 `/api/users/me/permission-checks` | 权限判定统一入口 |
| `stores/user.ts` | 当前用户、团队、token 存取 | 登录态唯一来源 |
| `stores/permission.ts` | 权限码集合 + `hasPerm()` + `rbacVersion` | 按钮级控制的基础 |
| `directives/perm.ts` | `v-perm="'project:task:verify'"` 指令，无权限则移除节点 | 各页面自己写 `v-if` 会写漏 |
| `layouts/DefaultLayout.vue` | 侧栏 + 顶栏 + 面包屑，菜单从 `/api/users/me/menus` 渲染 | 布局只能有一份，否则三套模板 |
| `components/AppTable.vue` | 统一分页表格（`page`/`size`/`total`/`items`） | 分页口径已在 `api-design.md` 定死 |
| `components/charts/` | ECharts 按需引入的封装（`useChart.ts` 管 resize 与 dispose） | 避免各自 `import * as echarts` |
| `types/api.d.ts` | 统一响应、分页、错误体类型 | 前后端契约的类型出口 |

**验收**：三线开工前，`npm run dev` 起得来，登录后任一业务页能拿到权限码并渲染菜单，`v-perm` 在无权限时能隐藏按钮。

> 为什么全给线 1：认证逻辑（双 token、刷新、失效）与这些基建耦合最深，拆给两个人反而要来回对齐。线 1 交付后，线 2/3 只写 `views/xxx` 与 `api/xxx.ts` 里的模块文件，不动公共文件。

## 三、每人的前后端工作量

每人都要写后端接口和自己的页面，不做前后端分人——接口与页面由同一人负责，改契约不用跨人沟通。

| 线 | 后端 | 前端 | 备注 |
| --- | --- | --- | --- |
| 线 1 | 认证 4 组 + RBAC 4 组 + 平台 2 组 | 登录/注册/会话管理/角色权限菜单配置 11 页 | 页面少但权限链路最深，调试成本高 |
| 线 2 | 项目/阶段/任务/计划/统计 6 组 | 工作台/看板/任务详情/周日月计划/成员 12 页 | 页面最多、交互最重（拖拽、看板、甘特） |
| 线 3 | 订单/退款/发票/工单/群聊/文件/文档/导出 8 组 | 账单/工单/群聊/文件树/文档编辑器 17 页 | 后端最重（金额、幂等、审批三段），前端也最重（WS + 协同编辑） |

**线 3 是瓶颈**。它的任务数（21）与页面数（17）都最多，且包含两个高难度模块：群聊 WS 与文档 CRDT。如果不做次序安排，它会拖住整体交付。

### 3.1 线 3 的建议次序

必须按批次做，不要平铺推进：

| 批次 | 任务 | 理由 |
| --- | --- | --- |
| **第 1 批（必须最先）** | T3-14 MQ 基础设施 → T3-15 消费者 → T3-01 套餐 → T3-02 订单支付 | MQ 是通知与导出的前置；支付是钱的闭环，不能晚 |
| **第 2 批** | T3-03 回调幂等 → T3-04 退款三段 → T3-05 发票 → T3-06 对账 | 全部围绕钱的正确性，一起做上下文切换少 |
| **第 3 批** | T3-09 通知 → T3-10 审计 → T3-11 导出 → T3-12 催收 → T3-13 模板偏好 | 治理类，依赖 MQ 已就位 |
| **第 4 批（可后置）** | T3-07 文件 → T3-08 文档 → T3-06a WS → T3-07a/b 分片预览 → T3-08a/b/c 协同编辑 | 协作类，与主线交付解耦，可延到第二批迭代 |

若只有两人可投入，建议：线 3 的**第 1、2 批**合并给一人，**第 3、4 批**暂缓，先保证"能收钱、能退款、能开票"。

## 四、依赖与里程碑

| 里程碑 | 完成条件 | 卡点 |
| --- | --- | --- |
| M0 地基 | 0A + 0B 全部勾完 | 线 1 独立完成，其他两人可先读文档与写页面静态稿 |
| M1 能登录 | T1-01～T1-05 完成，登录后能拿到权限码 | 线 2/3 的接口联调都等这个 |
| M2 能建项目派任务 | T2-01～T2-06 完成 | 依赖 M1 的租户上下文 |
| M3 能收钱 | T3-01～T3-05 完成 | 依赖 M1；与 M2 并行 |
| M4 全链路 | 三条线主干任务完成，`02-verify.sql` + 两个 runtime 脚本全 PASS | — |

## 五、防冲突的六条规则

1. **共用文件改动走 PR 评审**：`teamcollab-common/**`、`teamcollab-pojo/**`、`service/config|handler|aspect|interceptor|job|listener/**`、`frontend/src/{api,router,stores,directives,layouts,components}/**`（模块子目录除外）、`database/**`、`AGENTS.md`、`docs/**`。
2. **pojo 实体归表所属模块的线**：`TenantMemberEntity` 归线 2，其他线要用就调它的 Service，不改实体。
3. **分支命名**：`feat/line1-*`、`feat/line2-*`、`feat/line3-*`；合并前 rebase main，冲突优先改自己的文件。
4. **接口契约先行**：改 `api-design.md` 必须先在其他两人可见的群里说，不能先改代码后补文档。
5. **各自勾自己的验收项**：三份清单的 `[ ]` 只由本线负责人勾，不代勾。
6. **先拉后改，提交前再拉**：开工前与每次提交前都执行 `git fetch origin && git rebase origin/main`，冲突按 `AGENTS.md` 1.9.4 处理；编译不通过不许提交，禁止 `git add -A`。

## 六、每人开工第一件事

| 线 | 第一件事 |
| --- | --- |
| 线 1 | 0A + 0B 全做完再写业务；先跑通"登录 → 拿权限码 → 渲染菜单"这一条最小闭环 |
| 线 2 | 等 0A 的同时，把 12 个页面的静态稿按 `prototype/` 对齐做出来；M1 完成后接后端 |
| 线 3 | 等 0A 的同时，先验证 `outbox-verify.sh` 与 `redis-verify.sh` 能跑通，理解 MQ 与幂等再动手 |
