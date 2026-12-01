# TeamCollab 项目开发约定（AGENTS.md）

本文件是本仓库的最高优先级开发约定，所有 AI 助手与开发者在修改本仓库代码时必须遵守。
技术基线：JDK 17 + Spring Boot 3.5.16 + Spring Security 6.5 + MyBatis-Plus 3.5.7 + MySQL 8 + Redis 7 + RabbitMQ 3.13 + Vue 3.5 + Element Plus + Docker Compose。

## 零、全局开发纪律（先拉后改，强制）

所有参与本仓库开发的成员（含 AI 助手）在写第一行业务代码前，必须遵守以下顺序：

1. **先拉取**：开工前 `git checkout main && git pull origin main`，再建自己的 `feat/lineX-*` 分支；本地有未提交改动时先 `git stash` 或先提交到自己的分支，不许直接 pull。
2. **先编译**：拉取后先跑 `cd backend && mvn -q -DskipTests compile`；基线不通立刻在群里说明，禁止自己改公共类绕过。
3. **开发中同步**：至少每 2 小时 `git fetch origin && git rebase origin/main`，不要攒到最后一次性解决冲突。
4. **提交前再拉一次**：`git fetch origin && git rebase origin/main`，解决冲突并重新编译通过后，才能 `git add` / `git commit`。
5. **只提交自己的文件**：禁止 `git add -A` / `git commit -a`；只 add 自己模块的 `controller/{模块}`、`service/{模块}`、`mapper/{模块}`、`resources/mapper/{模块}`，以及本次确实改动的共用文件。
6. **冲突处理**：自己的业务文件自己解决；对方独占的文件找对方确认；共用文件由后提交者解决。禁止 `git checkout --theirs .` / `--ours .` 一把梭；禁止删除看不懂的冲突代码，先问再改。
7. **提交后**：推送自己的 `feat/lineX-*` 分支并开 PR；禁止直接推 `main`，禁止 `git push -f` 到 `main` 或别人的分支。

详细操作与冲突处理表见 [1.9 Git 纪律](#19-git-纪律先拉再改后提交强制)。本节与 1.9 冲突时，以更严格者为准。

## 一、总体架构：模块化单体 + 三 Maven 模块

本项目不是微服务，是**模块化单体 + 多 Maven 模块**。模块划分固定为三个，不增不减：

```
teamcollab/
├── backend/                         # 后端（Spring Boot 3.5.16 + JDK 17）
│   ├── pom.xml                      # 父 POM：聚合三模块 + dependencyManagement
│   ├── teamcollab-common/           # 公共层：constant/context/enums/exception/json/properties/result/utils
│   ├── teamcollab-pojo/             # 实体层：entity/dto/vo（纯数据，不依赖 common）
│   └── teamcollab-service/          # 业务层：8 个横切包 + 18 个业务模块（三层各一处）
├── frontend/                        # 前端（Vue 3.5 + Vite + Element Plus）
│   └── src/{api,views,components,stores,router,composables,utils,types,styles}
├── database/                        # 数据库
│   ├── schema/                      # 01-platform / 02-tenant / 03-project-rbac / 04-business
│   ├── init/                        # 平台与模板初始化数据
│   └── migration/                   # 版本化迁移
├── prototype/                       # 高保真原型（交互基线）
├── skills/                          # 项目技能库
└── docs/                            # 开发规划与归档
```

后端运行 `cd backend && mvn -q -DskipTests compile`；前端 `cd frontend && npm i && npm run dev`。
数据库按 `database/README.md` 的顺序执行。

### 1.0 权限模型：双层 + 项目级（强制）

这是本项目最容易理解错的地方，写代码前先对齐：

```
平台域（Platform）—— TeamCollab 自己运营 SaaS
  平台超级管理员（唯一，最终 BOSS）→ 平台客服（当前 1 人，按服务量可增配）
  超管：管员工、分配权限/菜单/角色、退款终审、兜底裁决
  客服：租户注册/登录协助、开通初始化、订单查询、退款初审、工单回访
  管：租户、套餐、订单、发票、平台账号、平台菜单
  管不到：租户内的项目、任务、成员隐私

租户域（Tenant）—— 一个团队
  团队超级管理员（组长 OWNER，唯一）→ 团队管理员
  管：成员与席位、项目、账单、团队审计

项目域（Project）—— 团队内每个项目各一套
  项目角色 / 项目权限 / 项目菜单
  从「项目模板」继承，项目内可裁剪，不同项目互不影响
  一人可在多个项目担任不同角色
```

**三条硬边界**：
1. 平台角色不能授予租户成员，租户身份不能进入平台后台；
2. 项目角色只在当前项目生效，不能跨项目、不能跨租户；
3. 团队级身份只有 `OWNER` / `ADMIN` 两个，其余身份都挂在项目下。

依赖方向严格单向：`teamcollab-service` → `teamcollab-pojo` → `teamcollab-common` 基础能力；业务模块之间不允许互相依赖。

### 1.1 三个 Maven 模块的职责边界

| 模块 | 固定包结构（只允许这些，不增不减） | 明确禁止 |
| --- | --- | --- |
| `teamcollab-common` | `constant`、`context`、`enums`、`exception`、`json`、`properties`、`result`、`utils`（共 8 个包，职责见 1.2） | 任何业务 Bean、业务 SQL、Controller、Mapper、业务 DTO/VO |
| `teamcollab-pojo` | `entity`（与表对应）、`dto`（入参/跨层传输）、`vo`（出参/视图） | 任何 Spring Bean、@Service/@Controller、业务方法、依赖其他业务模块 |
| `teamcollab-service` | **三层**：`controller`、`service`、`mapper`，三层各自下按模块建同名子包；**横切包**：`aspect`、`config`、`handler`、`interceptor`、`job`、`listener`、`security`、`websocket`；**18 个业务模块**：`auth / rbac / tenant / project / taskmodule / plan / ...`（三层各一处） | 不新增其他顶层包；禁止出现 `com.teamcollab.{模块}.controller`（模块在上）；业务模块里不放 config/handler/工具；任务模块必须叫 `taskmodule` |

### 1.2 common 的 8 个包各自放什么（强制）

| 包 | 放什么 | 示例 |
| --- | --- | --- |
| `constant` | 全局常量类，按功能拆类，不建大而全的常量类 | `AuthConstant`、`RedisKeyConstant`、`PermissionConstant` |
| `context` | 上下文对象，保存一次请求/会话内的共享状态 | `TenantContext`、`UserContext`（基于 ThreadLocal，用完必须 remove） |
| `enums` | 全局通用枚举（错误码、状态、通用类型） | `ResultCode`、`CommonStatus`、`TenantStatus`（`enum` 是 Java 关键字，包名必须用 `enums`） |
| `exception` | 异常类定义（不含处理器） | `BusinessException`、`AuthException`、`TenantException` |
| `json` | JSON 对象映射与序列化定制 | `LongToStringSerializer`、`LocalDateTimeDeserializer`、`JacksonConfig` 用到的自定义 mapper |
| `properties` | 外部 API 与中间件的配置属性类（`@ConfigurationProperties`） | `JwtProperties`、`RedisProperties`、`RabbitProperties`、`ThirdPartyApiProperties` |
| `result` | 统一返回结果与分页结构 | `Result<T>`、`PageResult<T>` |
| `utils` | 通用工具类（无业务语义、无状态） | `StringUtil`、`DateUtil`、`IdUtil`、`脱敏工具` |

> 注意区分：`common/exception` 只放**异常类定义**；全局异常处理器 `GlobalExceptionHandler` 放 `service/handler`（因为它依赖 Web 层与具体响应包装）。

### 1.3 service 的 8 个横切包各自放什么（强制）

| 包 | 放什么 | 示例 |
| --- | --- | --- |
| `aspect` | 自定义切面（注解驱动） | `@AuditLog` 切面、`@RequirePerm` 切面、`@RateLimit` 切面 |
| `config` | 应用配置类 | `WebMvcConfig`、`SecurityConfig`、`MybatisPlusConfig`、`RabbitConfig` |
| `handler` | 全局处理器 | `GlobalExceptionHandler` |
| `interceptor` | 拦截器与过滤器 | `JwtAuthenticationFilter`、`TenantHeaderInterceptor` |
| `job` | 定时任务 | `@Scheduled` 任务类（如 `OutboxRelayJob`、过期令牌清理） |
| `listener` | MQ 消费入口 | `AbstractIdempotentListener` 及各业务 Listener |
| `security` | 权限装载器接口 | `PermissionLoader`（实现放 `service/rbac`） |
| `websocket` | WebSocket 通信 | WS 接入、会话管理、消息推送 |

### 1.4 三层在上、模块在下（强制）

`teamcollab-service` 的包结构是**先分层、再分模块**：

```
teamcollab-service/src/main/java/com/teamcollab/
├── controller/                    # 【第一层】HTTP 入口
│   ├── auth/
│   │   └── AuthController.java
│   ├── rbac/
│   ├── project/
│   └── …
├── service/                       # 【第二层】业务逻辑
│   ├── auth/
│   │   ├── AuthService.java               # 接口
│   │   └── impl/
│   │       └── AuthServiceImpl.java       # 实现类
│   ├── common/
│   │   └── IdempotentService.java         # 公共能力（幂等、限流等）
│   ├── outbox/
│   │   └── OutboxService.java
│   └── …
├── mapper/                        # 【第三层】数据访问
│   ├── auth/
│   │   └── AuthMapper.java
│   ├── outbox/
│   │   └── OutboxEventMapper.java
│   └── …
│
└── ── 以下为横切包，不属于三层 ──
    ├── aspect/          @RequirePerm、@AuditLog 及其切面
    ├── config/          Security、MyBatis-Plus、Rabbit、CORS、Bean 装配
    ├── handler/         全局异常处理
    ├── interceptor/     JWT 过滤器、租户头拦截器
    ├── job/             定时任务（OutboxRelayJob 等）
    ├── listener/        MQ 消费入口
    ├── security/        权限装载器接口
    └── websocket/       WS 接入与推送
```

**四条硬规则**：

1. **三层顶格**：`controller`、`service`、`mapper` 直接位于 `com.teamcollab` 下，**不在模块包里再放三层**。这里最容易做反——写成 `com.teamcollab.auth.controller` 是错的。
2. **模块同名**：一个业务模块在三个层里各有一个同名子包，名字必须一致（`controller/project` ↔ `service/project` ↔ `mapper/project`）。
3. **新增模块 = 加三个同名目录**：`controller/xxx`、`service/xxx`（含 `impl`）、`mapper/xxx`，并在 `resources/mapper/xxx/` 放 XML。四处缺一不可。
4. **横切包不进三层**：配置、切面、异常、拦截器、定时任务、MQ 监听、WS 接入这些不属于任何业务模块，平铺在 `com.teamcollab` 下。

**当前 18 个业务模块**（三层各一份）：

| 模块 | 职责 | 归属 |
| --- | --- | --- |
| `auth` | 注册、登录、会话跟踪、验证码、改密、TOTP | 线 1 |
| `rbac` | 三域角色/权限/菜单、权限判定与缓存失效 | 线 1 |
| `platform` | 平台账号、租户运营、套餐与订阅 | 线 1 |
| `dict` | 数据字典，枚举口径统一出口 | 线 1 |
| `tenant` | 成员、邀请、席位、租户注销与数据交付 | 线 2 |
| `project` | 项目、模板、阶段、项目内角色/菜单 | 线 2 |
| `taskmodule` | 任务、完成条件、协作者、事件、延期、依赖、验收 | 线 2 |
| `plan` | 周计划（主线）、日计划、计划条目 | 线 2 |
| `comment` | 任务评论与 @ 提醒 | 线 2 |
| `stats` | 工作台看板、完成率趋势、成员负载 | 线 2 |
| `billing` | 订单、支付回调、退款、发票、对账、催收、成本 | 线 3 |
| `support` | 工单、回复、只读授权、SLA | 线 3 |
| `chat` | 频道、消息、已读游标（WS 接入在 `websocket`） | 线 3 |
| `file` | 目录、文件、历史版本、秒传与分片 | 线 3 |
| `doc` | 协作文档、块结构、行内评论、发布版本 | 线 3 |
| `audit` | 操作日志查询与导出 | 线 3 |
| `notification` | 站内信、模板渲染、渠道偏好 | 线 3 |
| `outbox` | 事务消息写入与投递（阶段 0 已交付） | 阶段 0 |

**资源目录同样按模块分**：`resources/mapper/{module}/XxxMapper.xml`，与 `mapper/{module}` 一一对应。
**服务接口名与实现类名**：`XxxService` 与 `XxxServiceImpl`，实现类放 `service/{module}/impl/`。
**包信息必须写**：每个模块包的 `package-info.java` 要写清职责与归属线，新人打开就知道这个包该谁维护。

### 1.5 分层调用规则（强制）

- 调用链固定：`Controller → Service 接口 → Service 实现类 → Mapper`，Controller 不直接调 Mapper，Service 不写 HTTP 相关代码。
- **Service 必须写成接口 + impl 实现类**：接口定义在 `service/{模块}/XxxService.java`，实现定义在 `service/{模块}/impl/XxxServiceImpl.java`，类名加 `Impl` 后缀，跨模块只暴露接口。
- DTO / VO 在 Controller 层完成转换，Mapper 只接收 entity 或查询 DTO。
- **Mapper 的 SQL 一律写在 XML 里**：Mapper 接口只声明方法签名，不写 `@Select` / `@Insert` / `@Update` / `@Delete` 注解 SQL；对应 XML 放 `resources/mapper/<模块>/XxxMapper.xml`，`namespace` 与接口全限定名一致。MyBatis-Plus 的 `BaseMapper` 只用于最基础的单表按主键增删改查，其余查询全部走 XML，禁止 `SELECT *`。
- 租户隔离统一由 `config` 中的 `TenantLineHandler` 按 `tenant_id` 注入，不在每个 SQL 里手写条件；平台级表在 `application.yml` 的 `teamcollab.tenant.ignore-tables` 声明。

### 1.6 前后端完全分离（强制）

本项目前后端分离，两端独立开发、独立构建、独立部署，只通过 HTTP + JSON 契约耦合。

| 约束 | 说明 |
| --- | --- |
| 后端不产出视图 | 只提供 RESTful JSON 接口；不引入 Thymeleaf / JSP / FreeMarker，不返回 ModelAndView，不写页面跳转逻辑 |
| 前端独立部署 | Vue 3 单独构建，通过 Vite 代理（开发）或 Nginx（生产）访问 `/api`；后端不托管前端静态资源 |
| 鉴权不依赖 Session | 用 JWT（`Authorization: Bearer`），后端保持无状态；跨域由 `config` 中的 CORS 配置放行白名单来源，不使用 Cookie 承载登录态 |
| 契约先行 | 接口以 `docs/api-design.md` 为准，前端按契约先行 mock；后端改契约必须同步改该文档并在提交说明里写明 |
| 数据流单向 | 前端只认 `dto` 入参与 `vo` 出参，后端不把 entity 直接抛给前端；Long 型 ID 统一序列化为字符串 |

### 1.6.1 Bean 注入方式（强制）

- **优先构造器注入**：业务类（Controller / Service / Mapper 的持有方）一律用构造器注入，依赖声明为 `private final`，不写 `@Autowired` 字段注入。
- 构造器注入无需 `@Autowired` 注解（Spring 4.3+ 单构造器自动装配）；多构造器时才在目标构造器上标 `@Autowired`。
- 允许用注解注入的两种情况：① 可选依赖或循环依赖确实无法消除时，用 `@Autowired(required = false)` 并写注释说明原因；② `@ConfigurationProperties` 配置类由 `@EnableConfigurationProperties` 装配，不手工 new。
- 禁止：`@Resource` 与 `@Autowired` 混用同一工程；禁止把依赖注入到 static 字段；禁止在 Service 里 new 另一个 Service。
- Lombok 的 `@RequiredArgsConstructor` 可用，但项目优先显式写构造器，便于阅读与断点。

### 1.6.2 主键生成策略（强制）

- **主键由后端生成，不接受前端传入，也不依赖数据库自增**：统一走 `common/utils` 的 `IdGenerator`（雪花算法，workId 由部署实例注入），保证分库分表后仍全局唯一。
- 数据库主键保持 `bigint unsigned`，去掉 `AUTO_INCREMENT`；插入前由 Service 填好 ID，Mapper 显式写入。
- 雪花 ID 超出 JS 的 2^53 安全整数，**所有返回前端的 ID 必须序列化为字符串**（`common/json` 的 `LongToStringSerializer` 或全局 Jackson 配置），前端一律按 string 处理，不做数值运算。
- 业务单号（订单号 / 退款单号 / 任务编号）与主键分离：主键不承载业务语义，单号按 `前缀-日期-序号` 规则由单号生成器产出。
- 过渡说明：当前 `database/01-schema.sql` 仍用 `AUTO_INCREMENT`，落地编码前统一替换为雪花 ID；替换前自增主键只允许后端写入，禁止前端指定。

### 1.6.3 数据库访问约定（强制）

- **禁止 `SELECT *`**：列名显式写出，避免加列后影响序列化与索引覆盖判断。
- **禁止在索引列上用函数**：`WHERE DATE(create_time) = ?`、`WHERE LEFT(name,2) = ?` 一律改写为范围条件或生成列。
- **深分页用游标**：禁止 `LIMIT 100000, 20`；改用 `WHERE id < #{lastId} ORDER BY id DESC LIMIT 20`。
- **批量操作分批**：单次 `IN` 不超过 500 个值，`INSERT` 批量不超过 500 行。
- **新增查询必须核对索引**：写 SQL 前先看 `docs/index-design.md` §2 有没有对应索引；没有就在同一个提交里补索引并登记。
- **慢查询阈值 200ms**：开发期开 `log_queries_not_using_indexes`，联调环境发现全表扫必须当缺陷处理。

### 1.7 后端编码顺序（强制）

一个新接口按下面的顺序写，每一步都先编译通过再写下一步：

```
1. Controller：定 RESTful 路径、HTTP 方法、权限码注解、入参 DTO、出参 VO、状态码
2. Service 接口：按用例定义方法签名，写清业务语义
3. Service 实现类：状态机校验 → 归属校验 → 变更 → 写审计 → 发事件，事务加在这一层
4. Mapper 接口：只声明方法签名与参数
5. Mapper XML：写 SQL，列名显式、参数 #{}
6. 回填注解：@RestController / @RequestMapping / @Valid / @Service / @Transactional /
   @Mapper / @TableName / @TableId / @TableField / @RequirePerm，逐个确认没有漏
```

理由：Controller 决定对外契约，先把契约钉死，Service 与 SQL 才有目标；SQL 最后写，避免为了凑实现而设计查询。

### 1.8 三人并行开发与文件归属（强制）

项目分三条开发线并行推进，**一个文件只归一条线所有**。跨线需求走 Service 接口，不改对方文件。

| 线 | 负责人 | 三层下的模块（独占） | 前端目录（独占） | Mapper XML |
| --- | --- | --- | --- | --- |
| 线 1 平台与权限 | 开发 A | `auth` `rbac` `platform` `dict` | `views/auth` `views/platform` | `mapper/auth` `mapper/rbac` `mapper/platform` `mapper/dict` |
| 线 2 交付主线 | 开发 B | `tenant` `project` `taskmodule` `plan` `comment` `stats` | `views/team` `views/project` `views/task` `views/plan` `views/workbench` | `mapper/tenant` `mapper/project` `mapper/taskmodule` `mapper/plan` `mapper/comment` `mapper/stats` |
| 线 3 商业与协作 | 开发 C | `billing` `support` `chat` `file` `doc` `audit` `notification` | `views/billing` `views/support` `views/chat` `views/file` `views/doc` | `mapper/billing` `mapper/support` `mapper/chat` `mapper/file` `mapper/doc` `mapper/audit` `mapper/notification` |

按新结构，一条线的"独占"意味着它拥有**三处同名子包 + 一处 XML 目录**：

```
controller/{模块}/   service/{模块}/ + service/{模块}/impl/   mapper/{模块}/   resources/mapper/{模块}/
```

**共用文件（改动必须走 PR 评审，同一时刻只有一人动手）**：
`teamcollab-common/**`、`teamcollab-pojo/**`、`service/config/**`、`service/handler/**`、`service/aspect/**`、`service/interceptor/**`、`service/job/**`、`service/listener/**`、`service/security/**`、`service/websocket/**`、`service/common/**`、`service/outbox/**`、`mapper/outbox/**`、`database/**`、`AGENTS.md`、`docs/api-design.md`、`frontend/src/{api,router,stores,directives,layouts,components}/**`（模块子目录除外）。

**协作规则**：
1. 共用文件由**阶段 0** 一次性搭好，三条线开工后不得各自改；确需新增公共能力，先在群里对齐再改。
2. 跨线调用只依赖对方 `com.teamcollab.service.{模块}.XxxService` 接口，不依赖实现类，不直接调对方 Mapper。
3. pojo 实体归「表所属模块」的线维护；共用实体（如 `TenantMemberEntity`）变更需通知另外两条线。
4. 每条线只勾自己的验收项，不代勾别人的。

### 1.9 Git 纪律：先拉、再改、后提交（强制）

三条线并行时，**冲突几乎全部来自"没先拉就改"**。下面四步是硬性的，不做就是违规。

#### 1.9.1 每天开工第一件事：拉取

```bash
git checkout main
git pull origin main          # 或 git pull --rebase origin main
git checkout -b feat/line1-<本次任务>   # 当天首次开工时建分支
```

- 拉完**必须先编译一遍**（`mvn -q -DskipTests compile`），确认基线是通的再动手。基线不通说明别人提交了坏代码，立刻在群里说，不要自己瞎改公共类。
- 本地有未提交改动时不许直接 pull：先 `git stash` 或先提交到自己分支。
- **禁止**在 main 上直接开发。

#### 1.9.2 开发过程中：至少每 2 小时同步一次

```bash
git fetch origin
git rebase origin/main        # 把 main 的新提交垫到自己分支下面
```

- 一天只在开工时拉一次，到晚上会遇到几十个文件的冲突；每 2 小时拉一次，冲突只是几行。
- rebase 后如果冲突，见 1.9.4。

#### 1.9.3 提交前：再拉一次，编译通过再提交

```bash
git fetch origin
git rebase origin/main        # 提交前必须再来一次
mvn -q -DskipTests compile    # 必须通过，编译不过不许提交
git add <只加自己的文件>
git commit -m "<type>(<scope>): <说明>"
git push origin feat/line1-xxx
```

- **不要 `git add -A` / `git commit -a`**：会把别人的改动、临时文件、target 目录一起提交。只 add 自己这次改的文件。
- 提交信息用 `feat/fix/docs/refactor/test/chore(模块): 说明`，一个功能一个提交。
- 推送后到 GitHub 开 PR，**不要自己合并到 main**，由负责人统一合并。

#### 1.9.4 冲突怎么处理

**先判断冲突落在谁的文件上**：

| 冲突位置 | 谁来解决 | 原则 |
| --- | --- | --- |
| 自己的业务文件（`controller/service/mapper` 下自己的模块） | 自己 | 保留自己的实现，把对方的接口变更合并进来 |
| 对方独占的业务文件 | **对方** | 不要自己改，找对方确认后由对方提交 |
| 共用文件（common / pojo / config / aspect / API 文档） | **后来者** | 保留双方意图，改动前先群里说一声 |
| `pom.xml` / `application.yml` | 后来者 | 只加自己的依赖或配置项，不删别人的 |

**标准动作**：

```bash
git status                    # 看清哪些文件冲突
# 逐个打开，找 <<<<<<< ======= >>>>>>> 三段标记
# 手工合并：保留需要的，删掉标记
git add <解决完的文件>
git rebase --continue         # 或 git merge --continue
mvn -q -DskipTests compile    # 解决后必须重新编译
```

**四条禁止**：
- 禁止 `git checkout --theirs .` 或 `--ours .` 一把梭——会静默丢掉对方一整天的代码。
- 禁止在没编译通过的情况下 `rebase --continue`。
- 禁止 `git push -f` 到 main 或别人的分支。
- 禁止删掉看不懂的冲突代码。**看不懂就停下来问**，删错的代价远高于问一句。

**冲突已经推上去怎么办**：在自己的分支上 `git revert` 或补一个修复提交，不要改写历史。

## 二、Maven POM 规范（参考 flashmind/backend，仅参考技术栈版本，不参考其架构）

### 2.1 父 POM 与坐标

- 父 POM 固定 `spring-boot-starter-parent` 3.5.16，`<relativePath/>` 置空；`java.version=17`。
- 坐标：`com.teamcollab:teamcollab:0.0.1-SNAPSHOT`；父 POM 用 `<modules>` 声明三个子模块。
- **依赖版本管理原则**：Spring Boot 官方管理的 starter 一律不写 `<version>`；只有父 POM 不管理的第三方库（如 MyBatis-Plus、JJWT）才在父 POM 的 `<properties>` 里定义版本属性并显式引用，子模块只写 GAV 不写版本。
- 版本集中在父 POM 的 `<dependencyManagement>`，禁止在子模块各自写版本号。

### 2.2 核心依赖清单与版本（本项目的固定技术栈）

| 依赖 | GAV | 版本 | scope / 说明 |
| --- | --- | --- | --- |
| Spring Boot 核心 | `spring-boot-starter` | 父 POM 管理 | 自动配置、日志、YAML |
| Web | `spring-boot-starter-web` | 父 POM 管理 | MVC + 内嵌 Tomcat + Jackson |
| 参数校验 | `spring-boot-starter-validation` | 父 POM 管理 | @Valid / Jakarta Validation |
| Lombok | `org.projectlombok:lombok` | 父 POM 管理 | `optional=true`，编译期 |
| MyBatis-Plus | `com.baomidou:mybatis-plus-spring-boot3-starter` | **3.5.7** | 父 POM 不管理，显式写版本；Spring Boot 3 必须用 `boot3` starter |
| MySQL 驱动 | `com.mysql:mysql-connector-j` | 父 POM 管理 | `runtime` |
| Redis | `spring-boot-starter-data-redis` | 父 POM 管理 | Lettuce + RedisTemplate |
| Spring Security | `spring-boot-starter-security` | 父 POM 管理 | 过滤器链 + BCrypt |
| RabbitMQ | `spring-boot-starter-amqp` | 父 POM 管理 | RabbitTemplate + @RabbitListener |
| JJWT api/impl/jackson | `io.jsonwebtoken:jjwt-*` | **0.11.5** | 三者必须同版本；impl 建议 runtime |
| 测试 | `spring-boot-starter-test` | 父 POM 管理 | `test` |
| 安全测试 | `spring-security-test` | 父 POM 管理 | `test` |

### 2.3 构建与插件

- 父 POM 配置 `spring-boot-maven-plugin`（版本由父 POM 管理）；只有聚合启动的 service 模块需要 repackage 成可执行 jar，common/pojo 不打包为可执行应用。
- 常用命令：`mvnw.cmd -DskipTests compile` / `mvnw.cmd test` / `mvnw.cmd clean package`。
- 依赖变更后用 `mvn dependency:tree` 检查传递依赖冲突；生产构建禁止依赖 SNAPSHOT 第三方库。

## 三、代码风格与注释（强制）

- 遵循 `skills/java-songshan-guidelines/` 中的嵩山版规约，本项目约定与手册冲突时以本文件为准。
- 缩进 4 个空格，禁止 Tab；单行不超过 120 字符；UTF-8 + Unix 换行。
- 类、方法、关键业务步骤都要写**清晰的中文注释**，说明"这一步做了什么、为什么这么做"，只允许单行 `//` 与多行 `/* ... */`，**不写文档注释 `/** ... */`**（覆盖嵩山手册的 Javadoc 推荐）。
- 命名用完整英文单词，禁止拼音与英文混用、禁止无意义缩写；DO / DTO / VO 后缀按手册例外处理。

## 四、项目级横切约定

| 主题 | 约定 |
| --- | --- |
| 多租户 | 共享库 + `tenant_id` 行级隔离，统一由 `service/config` 中的 `TenantLineHandler` 注入；业务表必备 `tenant_id`、`id`、`create_time`、`update_time`、`is_deleted` |
| 认证 | Spring Security 6.5 + JWT（JJWT 0.11.5），登录态/刷新令牌存 Redis；白名单集中在 service/config |
| 权限 | **双层 RBAC + 项目级授权**：① 平台域只设 2 类平台角色：超级管理员（唯一，最终 BOSS）+ 平台客服（扛租户整条服务链）；② 团队域只有 1 个团队超级管理员（组长 OWNER，唯一），团队级身份仅「组长 / 团队管理员」两个；③ 角色、权限、菜单**按项目独立一套**，从项目模板继承后可在项目内裁剪，不同项目互不影响；`aspect` 做注解鉴权，权限标识集中在 common/constant |
| 统一返回 | 成功直接返回资源或 `PageResult<T>`（不套壳）；失败返回 HTTP 状态码 + `common/result` 的 `Result<T>`（code/message），错误码见 `common/enums`；业务异常抛 `common/exception` 的异常类，由 `service/handler/GlobalExceptionHandler` 转译 |
| 日志 | SLF4J + 占位符，敏感数据脱敏；`@AuditLog` 切面记录操作审计 |
| 消息 | RabbitMQ 用于通知与异步解耦，消息体带唯一业务 ID 做幂等；生产端 outbox 保证一致性 |
| 上下文 | `common/context` 的 ThreadLocal 用完必须 remove，配合线程池尤其注意 |
| 分页 | 统一分页参数与返回结构，后端设置条数上限（MyBatis-Plus maxLimit=100） |
| 实时通信 | **上行 REST、下行 WebSocket**：发送消息走 REST 落库，WS 只推已落库的消息；握手校验 JWT 与租户上下文；心跳 30s；多实例用 Redis Pub/Sub `tc:chat:ch:{channelId}`；连不上时降级为 15s 轮询 |
| 对象存储 | 后端**只签发预签名凭证**，二进制不经应用服务器；路径 `tenant/{tid}/project/{pid}/file/{hash前2}/uuid.ext`；下载走 5 分钟签名 URL；扩展名白名单 + MIME 魔数校验 + 异步病毒扫描 |
| 协作文档 | 块结构 `content_json` 为唯一真相，`content_md` / `content_html` 都是派生可重建；协同编辑用 **Yjs（CRDT）**二进制帧，不用 OT；只有「发布」落历史版本 |
| 检索 | ES 只做检索不做鉴权：查询先按 `tenant_id` / `project_id` 过滤，权限在应用层二次校验 |
| 索引 | **一个新索引必须对应一条确定查询**，并在 `docs/index-design.md` §2 登记；加完必须 `EXPLAIN` 证明命中（`type` 不得为 `ALL`）；禁止给低区分度列建单列索引；发现前缀冗余立即删 |
| 消息队列 | 异步一律「本地事务写 `outbox_event` → 投递器发 MQ」，**业务代码禁止直接发消息**；消费必须幂等（Redis `SETNX` + 业务唯一键）；重试 5 次进死信，不无限重投 |
| Redis 定位 | Redis 只做加速，**任何"只在 Redis 里"的数据都不允许存在**；`maxmemory-policy` 是实例级，故拆两个实例：`cache`（`allkeys-lru`）与 `state`（`noeviction`）；Redis 挂了必须能回源 MySQL |
| 事务边界 | 跨库不做 XA；金额、权限、审批只在 MySQL 内闭环；非关系型数据一律可重建 |

## 五、前端约定（强制）

- Vue 3.5 + `<script setup>` Composition API + Element Plus + Pinia + Vue Router，按功能模块分包，与后端模块名对齐。
- **文件名规范**：所有文件名用**英文**，必须准确体现该页面/组件的作用，**禁止 `index.vue`、`index.ts` 之类的通用名**；**整个项目不允许出现同名文件**（同名组件必须靠目录区分也不允许，要改名）。
  - 正例：`views/project/ProjectList.vue`、`views/project/ProjectCreateWizard.vue`、`views/task/TaskForm.vue`、`views/task/TaskDetail.vue`、`api/project.ts`、`stores/permission.ts`；
  - 反例：`views/project/index.vue`、`views/task/index.vue`、`components/Index.vue`、两个 `List.vue`。
- 路由组件命名与文件名一致，路由 name 用英文 PascalCase（如 `ProjectList`）。
- API 请求层统一封装（axios 拦截器处理 token、错误码、取消重复请求），组件内不直接写 URL。
- 所有交互必须有 loading / empty / error / success 四态，禁止用 `alert` 提示错误。
- 视觉风格遵循 `skills/ui-design-taste/`：拒绝紫渐变、三等宽卡片、全站 Inter、无层级字号等 AI 模板脸。

### 5.1 与原型的关系（重要）

- `prototype/` 是**交互与视觉的参考示例，不是必须照抄的成品**。原型是单文件 HTML 演示，数据写死在页面里；前端要用 Vue 组件化重写，按模块拆分。
- 必须对齐的：页面清单与命名、字段与状态机的取值、权限码、业务规则文案（如"验收人≠负责人"）、导航分组。
- 允许优化的：信息架构与布局、组件拆分、空态与错误态、加载骨架、响应式断点。原型里为演示而存在的"视角切换器""演示数据看板"可以改成真实接口驱动。
- 判断标准：交互语义一致即可；样式与 DOM 结构以 Vue 组件重写为准，不逐像素复刻。
- 接口只认 `docs/api-design.md` 的 RESTful 契约，不按原型的写死数据反推接口。

### 5.2 统计图表（强制）

- 图表统一用 **ECharts 5**，不引入第二套图表库（不用 Chart.js / AntV / Highcharts），避免打包体积与主题分裂。
- 按需引入：只注册用到的图表与组件（`echarts/core` + `BarChart` / `LineChart` / `PieChart` + 必要 components），不整包 `import * as echarts`。
- 图表组件统一放 `components/charts/`，按用途命名（`TaskTrendChart.vue`、`WorkloadBarChart.vue`），禁止 `Chart.vue` 这类泛名。
- 视觉跟随设计变量，颜色取自 CSS 变量，不写死十六进制；同一页面不超过 5 个色系。
- 数据量超过 500 点开 `dataZoom` 或 `sampling: 'lttb'`；空数据走 ECharts 的 `title` 空态，不渲染空白画布。
- 禁用 3D 图、雷达图堆叠、默认花哨动效；折线不加阴影，柱状不加渐变。
- 图表必须可 resize（`ResizeObserver`），并在组件卸载时 `dispose()`，避免内存泄漏。

## 六、技能库使用约定

`skills/` 目录随仓库提交，按任务加载：

| 任务 | 加载技能 |
| --- | --- |
| 写/审 Java 服务端代码 | `java-songshan-guidelines` + `springboot-backend` |
| Maven POM 与依赖版本 | `springboot-backend` 第 6 节 POM 规范 |
| 代码安全与质量审查 | `java-code-audit`（市场版未安装，使用项目本地等价版） |
| 写/审 Vue 前端、文件命名 | `vue3-frontend` + `ui-design-taste` |
| 建表/写 SQL/索引优化 | `mysql-database` + `java-songshan-guidelines/references/05-MySQL数据库.md` |
| Git 提交、PR、并发协作 | `global-engineering` + 已安装的全局技能「Agentic Git 最佳实践」 |

## 七、变更流程

1. 确认架构与模块归属 → 2. 数据库 SQL → 3. pojo（entity/dto/vo）→ 4. **Controller** → 5. **Service 接口** → 6. **Service 实现类** → 7. **Mapper 接口** → 8. **Mapper XML** → 9. 前端 → 10. 测试与验证。顺序见 1.7，不得颠倒。
2. 提交采用原子提交，一个功能一个提交；commit message 用中文说明改动内容与原因。
3. 修改本文件需说明理由，并同步更新 `skills/README.md` 的索引。
