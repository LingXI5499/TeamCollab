# TeamCollab 项目开发约定（AGENTS.md）

本文件是本仓库的最高优先级开发约定，所有 AI 助手与开发者在修改本仓库代码时必须遵守。
技术基线：JDK 17 + Spring Boot 3.5.16 + Spring Security 6.5 + MyBatis-Plus 3.5.7 + MySQL 8 + Redis 7 + RabbitMQ 3.13 + Vue 3.5 + Element Plus + Docker Compose。

## 一、总体架构：模块化单体 + 三 Maven 模块

本项目不是微服务，是**模块化单体 + 多 Maven 模块**。模块划分固定为三个，不增不减：

```
teamcollab/
├── backend/                         # 后端（Spring Boot 3.5.16 + JDK 17）
│   ├── pom.xml                      # 父 POM：聚合三模块 + dependencyManagement
│   ├── teamcollab-common/           # 公共层：constant/context/enum/exception/json/properties/result/utils
│   ├── teamcollab-pojo/             # 实体层：entity/dto/vo（纯数据，不依赖 common）
│   └── teamcollab-service/          # 业务层：6 个横切包 + 13 个功能模块包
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
  平台超级管理员（唯一）→ 运营/财务/客服/审计/技术运维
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
| `teamcollab-common` | `constant`、`context`、`enum`、`exception`、`json`、`properties`、`result`、`utils`（共 8 个包，职责见 1.2） | 任何业务 Bean、业务 SQL、Controller、Mapper、业务 DTO/VO |
| `teamcollab-pojo` | `entity`（与表对应）、`dto`（入参/跨层传输）、`vo`（出参/视图） | 任何 Spring Bean、@Service/@Controller、业务方法、依赖其他业务模块 |
| `teamcollab-service` | **横切包**：`aspect`、`config`、`handler`、`interceptor`、`task`、`websocket`；**功能模块包**：`auth / rbac / tenant / project / taskmodule / plan / ...`，每个模块内部 `controller` + `service`（接口 + impl）+ `mapper`（接口 + XML） | 不新增其他顶层包；业务模块里不放 config/handler/工具（这些放模块级横切包）；业务任务模块必须叫 `taskmodule`，避免与横切包 `task` 重名 |

### 1.2 common 的 8 个包各自放什么（强制）

| 包 | 放什么 | 示例 |
| --- | --- | --- |
| `constant` | 全局常量类，按功能拆类，不建大而全的常量类 | `AuthConstant`、`RedisKeyConstant`、`PermissionConstant` |
| `context` | 上下文对象，保存一次请求/会话内的共享状态 | `TenantContext`、`UserContext`（基于 ThreadLocal，用完必须 remove） |
| `enum` | 全局通用枚举（错误码、状态、通用类型） | `ResultCode`、`CommonStatus`、`TenantStatus` |
| `exception` | 异常类定义（不含处理器） | `BusinessException`、`AuthException`、`TenantException` |
| `json` | JSON 对象映射与序列化定制 | `LongToStringSerializer`、`LocalDateTimeDeserializer`、`JacksonConfig` 用到的自定义 mapper |
| `properties` | 外部 API 与中间件的配置属性类（`@ConfigurationProperties`） | `JwtProperties`、`RedisProperties`、`RabbitProperties`、`ThirdPartyApiProperties` |
| `result` | 统一返回结果与分页结构 | `Result<T>`、`PageResult<T>`、`ResultCode`（错误码枚举也可放这里） |
| `utils` | 通用工具类（无业务语义、无状态） | `StringUtil`、`DateUtil`、`IdUtil`、`脱敏工具` |

> 注意区分：`common/exception` 只放**异常类定义**；全局异常处理器 `GlobalExceptionHandler` 放 `service/handler`（因为它依赖 Web 层与具体响应包装）。

### 1.3 service 的 6 个横切包各自放什么（强制）

| 包 | 放什么 | 示例 |
| --- | --- | --- |
| `aspect` | 自定义切面（注解驱动） | `@AuditLog` 切面、`@PermissionCheck` 切面、`@RateLimit` 切面 |
| `config` | 应用配置类 | `WebMvcConfig`、`TenantConfig`、`ThreadPoolConfig`、`MybatisPlusConfig`、`WebSocketConfig` |
| `handler` | 全局处理器 | `GlobalExceptionHandler`、`WebSocketHandler`、`消息监听 handler` |
| `interceptor` | 拦截器 | `TenantInterceptor`、`JwtInterceptor`、`RateLimitInterceptor` |
| `task` | 定时任务 | `@Scheduled` 任务类（如过期令牌清理、统计汇总） |
| `websocket` | WebSocket 通信 | `WebSocketServer`、会话管理、消息推送 |

### 1.4 业务层按功能模块分包（强制）

`teamcollab-service` 内部**按功能模块分包**，不按技术分层平铺。每个功能模块内部固定三层，Service 必须接口 + 实现类：

```
teamcollab-service/src/main/java/com/teamcollab/
├── aspect/                    # 横切：自定义切面
├── config/                    # 横切：配置类
├── handler/                   # 横切：全局异常处理、WebSocket handler
├── interceptor/               # 横切：拦截器
├── task/                      # 横切：定时任务
├── websocket/                 # 横切：WebSocket 通信
├── auth/                      # 【功能模块】认证登录
│   ├── controller/AuthController.java
│   ├── service/AuthService.java              # 接口
│   ├── service/impl/AuthServiceImpl.java     # 实现类
│   └── mapper/AuthMapper.java                # 接口 + 对应 XML
├── rbac/                      # 【功能模块】角色权限
│   ├── controller/RoleController.java
│   ├── service/RoleService.java
│   ├── service/impl/RoleServiceImpl.java
│   └── mapper/RoleMapper.java
├── tenant/                    # 【功能模块】团队、成员、邀请、席位
├── project/                   # 【功能模块】项目、模板、阶段、项目角色/菜单
├── taskmodule/                # 【功能模块】任务、完成条件、延期、依赖（避免与横切包 task 重名）
├── plan/                      # 【功能模块】周计划（主线）、日计划、计划条目
├── comment/                   # 【功能模块】任务评论、@ 提醒
├── notification/              # 【功能模块】站内信、邮件/SMS 触达
├── stats/                     # 【功能模块】工作台看板、统计报表（仅聚合查询）
├── platform/                  # 【功能模块】租户运营、套餐、平台账号
├── billing/                   # 【功能模块】订单、支付回调、退款、发票、对账、成本
├── support/                   # 【功能模块】工单、客服只读授权
├── chat/                      # 【功能模块】项目群聊、消息、已读游标
├── file/                      # 【功能模块】项目目录、文件、历史版本（对象存储元数据）
├── doc/                       # 【功能模块】项目协作文档（块结构、协同编辑、行内评论、发布版本）
├── audit/                     # 【功能模块】操作审计查询与导出
└── dict/                      # 【功能模块】数据字典（枚举口径统一出口）
```

对应资源目录同样按模块分：`resources/mapper/auth/`、`resources/mapper/rbac/` ……
新增功能模块 = 新增一个包目录，三层跟着模块走，**不允许**把所有 Controller 塞进一个 `controller` 包。
**注意命名冲突**：横切包已有 `task`（定时任务），业务模块的任务功能改名为 `taskmodule`，其他模块同理避免与横切包同名。

### 1.5 分层调用规则（强制）

- 调用链固定：`Controller → Service 接口 → Service 实现类 → Mapper`，Controller 不直接调 Mapper，Service 不写 HTTP 相关代码。
- **Service 必须写成接口 + impl 实现类**：接口定义在 `<模块>/service/XxxService.java`，实现定义在 `<模块>/service/impl/XxxServiceImpl.java`，类名加 `Impl` 后缀，跨模块只暴露接口。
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

项目分三条开发线并行推进，**一个文件只归一条线所有**，跨线需求通过 Service 接口调用，不改对方文件。

| 线 | 负责人 | 后端包（独占） | 前端目录（独占） | 资源文件 |
| --- | --- | --- | --- | --- |
| 线 1 平台与权限 | 开发 A | `auth` `rbac` `platform` `dict` | `views/auth` `views/platform` | `resources/mapper/auth` `mapper/rbac` `mapper/platform` |
| 线 2 交付主线 | 开发 B | `tenant` `project` `taskmodule` `plan` `comment` `stats` | `views/team` `views/project` `views/task` `views/plan` `views/workbench` | `resources/mapper/tenant` `mapper/project` `mapper/taskmodule` `mapper/plan` |
| 线 3 商业与协作 | 开发 C | `billing` `support` `chat` `file` `doc` `notification` `audit` | `views/billing` `views/support` `views/chat` `views/file` `views/doc` | `resources/mapper/billing` `mapper/support` `mapper/chat` `mapper/file` `mapper/doc` |

**共用文件（改动必须走 PR 评审，且同一时刻只有一人动手）**：
`teamcollab-common/**`、`teamcollab-pojo/**`、`service/config/**`、`service/handler/**`、`service/aspect/**`、`service/interceptor/**`、`database/**`、`AGENTS.md`、`docs/api-design.md`。

**协作规则**：
1. 共用文件由**阶段 0** 一次性搭好（见 `docs/dev-plan/`），三条线开工后不得各自改公共类；确需新增公共能力，先在群里对齐再改。
2. 跨线调用只依赖对方 `service/XxxService` 接口，不依赖实现类，不直接查对方 Mapper。
3. pojo 里的实体归「表所属模块」的线维护；共用实体（如 `TenantMemberEntity`）变更需通知另外两条线。
4. 分支策略：`feat/line1-*`、`feat/line2-*`、`feat/line3-*`，合并前 rebase main，冲突优先改自己的文件。
5. 每条线自己写自己的 `xxl` 任务文档勾选进度（见 `docs/dev-plan/` 三份清单），不代勾别人的验收项。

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
| 多租户 | 共享库 + `tenant_id` 行级隔离，统一由 common 中租户拦截器注入；业务表必备 `tenant_id`、`id`、`create_time`、`update_time`、`is_deleted` |
| 认证 | Spring Security 6.5 + JWT（JJWT 0.11.5），登录态/刷新令牌存 Redis；白名单集中在 service/config |
| 权限 | **双层 RBAC + 项目级授权**：① 平台域只有 1 个超级管理员（唯一）统管租户、套餐、订单，配 6 类平台角色；② 团队域只有 1 个团队超级管理员（组长 OWNER，唯一），团队级身份仅「组长 / 团队管理员」两个；③ 角色、权限、菜单**按项目独立一套**，从项目模板继承后可在项目内裁剪，不同项目互不影响；`aspect` 做注解鉴权，权限标识集中在 common/constant |
| 统一返回 | 成功直接返回资源或 `PageResult<T>`（不套壳）；失败返回 HTTP 状态码 + `common/result` 的 `Result<T>`（code/message），错误码见 `common/enum`；业务异常抛 `common/exception` 的异常类，由 `service/handler/GlobalExceptionHandler` 转译 |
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
