# TeamCollab 工程骨架与包结构约定

> 本文件只描述**目录、包、依赖方向与命名规则**，不含任何实现代码。
> 与 `AGENTS.md` 冲突时以 `AGENTS.md` 为准；本文件是它的展开版，供三人并行开发时对照落位。

## 1. 仓库总览

```
task/
├── backend/                     # Spring Boot 3.5.16 + JDK 17，三个 Maven 模块
│   ├── pom.xml                  # 父 POM：聚合 + dependencyManagement
│   ├── teamcollab-common/       # 公共层：8 个包
│   ├── teamcollab-pojo/         # 实体层：3 个包，纯数据
│   └── teamcollab-service/      # 业务层：6 横切包 + 14 功能模块
├── frontend/                    # Vue 3.5 + TS + Vite + Element Plus
│   └── src/{api,views,components,stores,router,composables,utils,types,styles}
├── database/                    # 01-schema / 02-verify / 03-seed / 04-nosql
├── docs/                        # api-design、dev-plan 三份清单、评审与归档
├── prototype/                   # 高保真原型，交互参考，不照抄
└── skills/                      # 项目技能库（Java / Vue / MySQL / 工程规范）
```

依赖方向严格单向：`service → pojo → common`。反向依赖、业务模块之间互相依赖都禁止。

## 2. teamcollab-common：8 个包

| 包 | 放什么 | 禁止 |
| --- | --- | --- |
| `constant` | 全局常量，按功能拆类：`AuthConstant`、`RedisKeyConstant`、`PermissionConstant` | 不建大而全的常量类 |
| `context` | ThreadLocal 上下文与登录主体：`UserContext`、`TenantContext`、`LoginUser` | 不存业务数据；用完必须 `remove` |
| `enums` | 通用枚举：`ResultCode`、状态枚举 | **目录名用 `enums`**，`enum` 是 Java 关键字，不能作包名 |
| `exception` | 异常类定义：`BusinessException`、`AuthException`、`TenantException` | 不放异常处理器 |
| `json` | Jackson 定制：`LongToStringSerializer`、日期反序列化器 | 不放配置类（配置在 service/config） |
| `properties` | `@ConfigurationProperties` 类：`JwtProperties`、`TenantProperties` | 不放业务配置项 |
| `result` | `Result<T>`（错误响应体）、`PageResult<T>`（分页） | 成功响应不套壳，直接返回资源 |
| `utils` | 无状态工具：`JwtUtil`、`IdGenerator`、脱敏工具 | 不依赖 Spring 容器、不查库 |

## 3. teamcollab-pojo：3 个包

| 包 | 内容 | 约定 |
| --- | --- | --- |
| `entity` | 与表一一对应，`XxxEntity` | 只允许 MyBatis-Plus 注解（`@TableName`/`@TableId`）；生成列不声明字段 |
| `dto` | 入参，`XxxDTO` | 用 Jakarta Validation 注解做基础校验；业务校验放 Service |
| `vo` | 出参，`XxxVO` | 不返回 entity；ID 用 string 或已确认在安全整数范围内 |

pojo 只依赖 `jakarta.validation-api`、`lombok`、`mybatis-plus-annotation`，不引 Spring。

## 4. teamcollab-service：7 个横切包

| 包 | 内容 |
| --- | --- |
| `aspect` | `@RequirePerm`、`@AuditLog`、`@RateLimit` 及其切面 |
| `config` | `SecurityConfig`、`MybatisPlusConfig`、`TenantLineHandlerImpl`、`WebMvcConfig`、`JwtConfig`、`RabbitConfig`（exchange/queue/binding 声明）、线程池、WebSocket |
| `handler` | `GlobalExceptionHandler`、WebSocket handler |
| `interceptor` | `JwtAuthenticationFilter`、`TenantHeaderInterceptor`、限流拦截器 |
| `job` | `@Scheduled` 定时任务：`OutboxRelayJob`（扫 `outbox_event` 投递，500ms）、`DunningScanJob`（催收扫描，1min）、`SessionCleanupJob`、`ExportCleanupJob`、`OverdueNotifyJob` |
| `listener` | MQ 消费入口统一放这里，**只做反序列化 + 幂等校验 + 调 Service**，不写业务逻辑：`NotifyListener`、`SearchSyncListener`、`ChatPushListener`、`ExportRunListener` |
| `websocket` | 群聊与协作文档推送：`ChatWebSocketHandler`（握手鉴权、订阅校验）、`DocCollabHandler`（Yjs 帧转发）、`ChatSessionRegistry`（成员 → 连接）、`ChatPushService`（本地广播） |

**分工红线**：

- `job.OutboxRelayJob` 是**唯一**能发 MQ 的地方，业务 Service 只写 `outbox_event` 表，不注入 `RabbitTemplate`。
- `listener` 里禁止直接调 Mapper 改业务表，必须经 `service/XxxService`，否则幂等与审计会漏。
- 消费者抛异常不吞：抛出去交给 §3.6 的退避队列，吞掉会让消息"成功消费但其实没处理"。

## 5. teamcollab-service：14 个功能模块

每个模块内部固定三层，Service 必须接口 + 实现类：

```
<模块>/
├── controller/     XxxController.java     只做参数校验与 DTO/VO 转换
├── service/        XxxService.java        接口，按用例定义方法
├── service/impl/   XxxServiceImpl.java    实现，事务在这一层
└── mapper/         XxxMapper.java         只声明方法签名
resources/mapper/<模块>/XxxMapper.xml      SQL 全部写在 XML
```

| 模块 | 职责 | 归属线 |
| --- | --- | --- |
| `auth` | 注册、登录、登出、刷新、改密、验证码、双因子、会话跟踪 | 线 1 |
| `rbac` | 三域权限判定、权限目录、角色授权 | 线 1 |
| `platform` | 平台账号、租户运营、套餐维护 | 线 1 |
| `dict` | 数据字典与枚举口径出口 | 线 1 |
| `tenant` | 团队、成员、邀请、席位 | 线 2 |
| `project` | 项目、模板、阶段、项目角色与菜单 | 线 2 |
| `taskmodule` | 任务、完成条件、延期、依赖 | 线 2 |
| `plan` | 周计划（主线）、日计划、计划条目 | 线 2 |
| `comment` | 任务评论与 @ 提醒 | 线 2 |
| `stats` | 工作台看板、统计报表（只读聚合） | 线 2 |
| `billing` | 订单、支付回调、退款、发票、对账、成本 | 线 3 |
| `support` | 工单、客服只读授权 | 线 3 |
| `chat` | 项目群聊、消息、已读游标（WS 接入层在 `service/websocket`，本模块只管落库与查询） | 线 3 |
| `file` | 项目目录、文件、历史版本 | 线 3 |
| `doc` | 项目协作文档：块结构、协同编辑接入、行内评论、发布版本 | 线 3 |
| `notification` | 站内信、邮件/SMS 触达 | 线 3 |
| `audit` | 操作审计查询与导出 | 线 3 |

> `taskmodule` 命名是为了避开横切包 `task`（定时任务），不是笔误。

## 6. 前端骨架

```
frontend/src/
├── api/            按后端模块分文件：auth.ts / rbac.ts / project.ts / billing.ts ...
├── views/          与后端模块同名目录：auth / platform / team / project / task / plan
│                   / workbench / billing / support / chat / file / doc
├── components/     跨页复用组件；图表统一放 components/charts/
├── stores/         Pinia：permission.ts（权限与菜单）、user.ts、team.ts
├── router/         index.ts + 按模块拆分的路由表
├── composables/    组合式复用逻辑：usePagination、usePermission、useEcharts
├── utils/          请求封装、格式化、下载签名
├── types/          与 VO 对齐的 TS 类型
└── styles/         设计变量与主题
```

**命名红线**：文件名必须英文且能读出用途；禁止 `index.vue` / `index.ts`；全项目不允许同名文件。

## 7. 分层与依赖红线

| 编号 | 红线 |
| --- | --- |
| R1 | Controller 不直接调 Mapper；Service 不写 HTTP 相关代码 |
| R2 | 跨模块只依赖对方 `Service` 接口，不依赖 `Impl`，不查对方 Mapper |
| R3 | SQL 一律写 XML，Mapper 接口不写注解 SQL；禁止 `SELECT *` |
| R4 | 事务加在 `ServiceImpl`，边界以用例为单位，不跨模块 |
| R5 | 多租户条件由 `TenantLineHandler` 注入，XML 里不重复手写；平台级表在 `ignore-tables` 声明 |
| R6 | 主体 ID 由后端生成（雪花），前端不得传 ID；返回前端的 ID 序列化为字符串 |
| R7 | 成功响应不套壳；失败统一 `{code,message}`，code 只用 400/401/403/404/409/500 |
| R8 | 共用文件（common / pojo / config / handler / aspect / interceptor / database / 文档）改动走评审 |

## 8. 三线落位速查

| 线 | 后端包 | 前端目录 | 任务清单 |
| --- | --- | --- | --- |
| 线 1 平台与权限 | `auth` `rbac` `platform` `dict` | `views/auth` `views/platform` | `docs/dev-plan/line1-platform-rbac.md` |
| 线 2 交付主线 | `tenant` `project` `taskmodule` `plan` `comment` `stats` | `views/team` `views/project` `views/task` `views/plan` `views/workbench` | `docs/dev-plan/line2-delivery-core.md` |
| 线 3 商业与协作 | `billing` `support` `chat` `file` `doc` `notification` `audit` | `views/billing` `views/support` `views/chat` `views/file` `views/doc` | `docs/dev-plan/line3-billing-collab.md` |
