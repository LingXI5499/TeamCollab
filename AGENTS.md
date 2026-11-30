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
├── tenant/                    # 【功能模块】团队与租户
├── project/                   # 【功能模块】项目与模板
├── taskmodule/                # 【功能模块】阶段、任务、完成条件（避免与横切包 task 重名，用 taskmodule）
├── plan/                      # 【功能模块】周计划、日计划
└── ...
```

对应资源目录同样按模块分：`resources/mapper/auth/`、`resources/mapper/rbac/` ……
新增功能模块 = 新增一个包目录，三层跟着模块走，**不允许**把所有 Controller 塞进一个 `controller` 包。
**注意命名冲突**：横切包已有 `task`（定时任务），业务模块的任务功能改名为 `taskmodule`，其他模块同理避免与横切包同名。

### 1.5 分层调用规则（强制）

- 调用链固定：`Controller → Service 接口 → Service 实现类 → Mapper`，Controller 不直接调 Mapper，Service 不写 HTTP 相关代码。
- **Service 必须写成接口 + impl 实现类**：接口定义在 `<模块>/service/XxxService.java`，实现定义在 `<模块>/service/impl/XxxServiceImpl.java`，类名加 `Impl` 后缀，跨模块只暴露接口。
- DTO / VO 在 Controller 层完成转换，Mapper 只接收 entity 或查询 DTO。
- Mapper 使用 MyBatis-Plus 的 BaseMapper 基础能力，复杂查询写在对应模块的 `resources/mapper/<模块>/XxxMapper.xml`；租户隔离统一由 common 中的租户拦截器按 `tenant_id` 处理，不在每个 SQL 里手写。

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
| 统一返回 | `common/result` 的 `Result<T>` / `PageResult<T>`，错误码 `common/enum`；业务异常抛 `common/exception` 的异常类，由 `service/handler/GlobalExceptionHandler` 转译 |
| 日志 | SLF4J + 占位符，敏感数据脱敏；`@AuditLog` 切面记录操作审计 |
| 消息 | RabbitMQ 用于通知与异步解耦，消息体带唯一业务 ID 做幂等；生产端 outbox 保证一致性 |
| 上下文 | `common/context` 的 ThreadLocal 用完必须 remove，配合线程池尤其注意 |
| 分页 | 统一分页参数与返回结构，后端设置条数上限（MyBatis-Plus maxLimit=100） |

## 五、前端约定（强制）

- Vue 3.5 + `<script setup>` Composition API + Element Plus + Pinia + Vue Router，按功能模块分包，与后端模块名对齐。
- **文件名规范**：所有文件名用**英文**，必须准确体现该页面/组件的作用，**禁止 `index.vue`、`index.ts` 之类的通用名**；**整个项目不允许出现同名文件**（同名组件必须靠目录区分也不允许，要改名）。
  - 正例：`views/project/ProjectList.vue`、`views/project/ProjectCreateWizard.vue`、`views/task/TaskForm.vue`、`views/task/TaskDetail.vue`、`api/project.ts`、`stores/permission.ts`；
  - 反例：`views/project/index.vue`、`views/task/index.vue`、`components/Index.vue`、两个 `List.vue`。
- 路由组件命名与文件名一致，路由 name 用英文 PascalCase（如 `ProjectList`）。
- API 请求层统一封装（axios 拦截器处理 token、错误码、取消重复请求），组件内不直接写 URL。
- 所有交互必须有 loading / empty / error / success 四态，禁止用 `alert` 提示错误。
- 视觉风格遵循 `skills/ui-design-taste/`：拒绝紫渐变、三等宽卡片、全站 Inter、无层级字号等 AI 模板脸。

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

1. 确认架构与模块归属 → 2. 数据库 SQL → 3. pojo（entity/dto/vo）→ 4. mapper → 5. Service 接口与实现 → 6. Controller → 7. 前端 → 8. 测试与验证。
2. 提交采用原子提交，一个功能一个提交；commit message 用中文说明改动内容与原因。
3. 修改本文件需说明理由，并同步更新 `skills/README.md` 的索引。
