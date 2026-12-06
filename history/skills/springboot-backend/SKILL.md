---
name: springboot-backend
description: TeamCollab 后端开发技能。Spring Boot 3.5.16 / MyBatis-Plus 3.5.7 的三模块 POM 规范、common 8 包 / pojo 3 包 / service 6 横切包 + 功能模块包结构、Service 接口+impl、JWT/RBAC/多租户/Redis/RabbitMQ 落地。
---

# Spring Boot 后端开发（TeamCollab）

技术基线：JDK 17 + Spring Boot 3.5.16 + Spring Security 6.5 + MyBatis-Plus 3.5.7 + MySQL 8 + Redis 7 + RabbitMQ 3.13。
**最高约束见仓库根 `AGENTS.md`；代码风格见 `java-songshan-guidelines`；POM 仅参考 flashmind/backend 的技术栈版本，不参考其单模块架构。**

## 一、先确认归属，再动手

1. 这个改动属于哪个功能模块（auth / rbac / tenant / project / taskmodule / plan / notification / stats / platform）？
2. 它该落在哪个 Maven 模块与包：
   - `common`：8 个固定包 `constant` / `context` / `enum` / `exception` / `json` / `properties` / `result` / `utils`；
   - `pojo`：`entity` / `dto` / `vo`；
   - `service`：6 个横切包 `aspect` / `config` / `handler` / `interceptor` / `task` / `websocket`，以及各功能模块内的 `controller` / `service` / `mapper`。
3. 依赖是否单向：service → pojo → common，禁止反向依赖，禁止业务模块间互相依赖。

## 二、三模块完整包结构（强制）

```
teamcollab-common/src/main/java/com/teamcollab/
├── constant/       全局常量类（AuthConstant / RedisKeyConstant / PermissionConstant）
├── context/        上下文（TenantContext / UserContext，ThreadLocal 用完 remove）
├── enum/           通用枚举（ResultCode / CommonStatus / TenantStatus）
├── exception/      异常类定义（BusinessException / AuthException / TenantException）
├── json/           JSON 映射定制（Long 转 String 序列化器、日期反序列化器）
├── properties/     外部 API / 中间件配置属性（JwtProperties / RedisProperties / ThirdPartyApiProperties）
├── result/         统一返回（Result<T> / PageResult<T>）
└── utils/          通用工具类（StringUtil / DateUtil / 脱敏工具）

teamcollab-pojo/src/main/java/com/teamcollab/
├── entity/         与表对应的实体（UserEntity / ProjectEntity）
├── dto/            入参 / 跨层传输（UserCreateDTO / TaskQueryDTO）
└── vo/             出参 / 视图（UserVO / ProjectDetailVO）

teamcollab-service/src/main/java/com/teamcollab/
├── aspect/         @AuditLog / @PermissionCheck / @RateLimit 切面
├── config/         WebMvcConfig / TenantConfig / MybatisPlusConfig / ThreadPoolConfig / WebSocketConfig
├── handler/        GlobalExceptionHandler / WebSocketHandler / 消息 handler
├── interceptor/    TenantInterceptor / JwtInterceptor / RateLimitInterceptor
├── task/           @Scheduled 定时任务（过期令牌清理、统计汇总）
├── websocket/      WebSocketServer / 会话管理 / 消息推送
├── auth/           【模块】controller + service(接口) + service/impl + mapper
├── rbac/           【模块】同上
├── tenant/         【模块】同上
├── project/        【模块】同上
├── taskmodule/     【模块】同上（避免与横切包 task 重名）
└── plan/           【模块】同上
```

**禁止**：common 放业务 Bean/SQL；pojo 放 Spring 注解和业务方法；service 的模块包里放 config / handler / 工具；新增顶层包。

## 三、写一个功能模块的固定顺序

先后端契约、再实现、最后 SQL，顺序不得颠倒（见 AGENTS.md 1.7）：

```
0. 前置：pojo 的 entity / dto / vo，common 的错误码与常量（每个接口都要用）
1. controller：<模块>/controller/XxxController.java，定 RESTful 路径、HTTP 方法、
   权限码注解、入参 DTO、出参 VO、状态码；只做参数校验与 DTO/VO 转换
2. service 接口：<模块>/service/XxxService.java，按用例定义方法签名
3. service 实现：<模块>/service/impl/XxxServiceImpl.java，状态机 → 归属 → 变更 → 审计 → 事件
4. mapper 接口：<模块>/mapper/XxxMapper.java，只声明方法签名
5. mapper XML：resources/mapper/<模块>/XxxMapper.xml，写 SQL
6. 回填注解：@RestController / @RequestMapping / @Valid / @Service / @Transactional /
   @Mapper / @TableName / @TableId / @TableField / @RequirePerm 逐个确认
7. 横切：需要审计加 @AuditLog 切面、需要通知发 MQ 事件
8. 测试：Service 用 Mockito；Controller 用 @WebMvcTest；SQL 与租户用集成测试
```

## 四、Controller 约定

- `@RestController` + `@RequestMapping("/api/<模块>")`，URL 小写连字符或复数名词，与原型一致。
- 只用 `@Valid` / `@Validated` 做基础校验，业务校验放 Service。
- 返回 `common/result` 的 `Result<T>` / `PageResult<T>`；不直接返回 Entity，出参转 VO。
- 鉴权用方法级注解（如 `@PreAuthorize("hasAuthority('task:create')")`），在 `aspect` 里实现，不在方法体里手写角色判断。
- Controller 不 try-catch 业务异常，交给 `service/handler/GlobalExceptionHandler`。

## 五、Service 约定（接口 + 实现类，强制）

- **必须接口 + impl**：接口 `<模块>/service/XxxService.java`，实现 `<模块>/service/impl/XxxServiceImpl.java`，类名 `Impl` 后缀；跨模块只暴露接口。
- 实现类写清中文注释说明每一步业务动作。
- 事务加在实现类方法上（`readOnly = true` 用于纯查询）；事务边界以用例为单位，不跨模块。
- 状态机集中在单一 Service 方法里：校验当前状态 → 校验条件 → 变更状态 → 记录审计 → 发事件。
- 多租户资源操作前必须校验归属租户，不信任前端传来的 `tenantId`。
- 并发更新用版本号 `version` 或带条件更新防丢失更新。

## 六、Mapper 约定

- 接口放 `<模块>/mapper/`，XML 放 `resources/mapper/<模块>/`；namespace 与接口全限定名一致。
- **SQL 一律写 XML**：Mapper 接口不写 `@Select` / `@Insert` / `@Update` / `@Delete` 注解 SQL，接口只留方法签名。
- `BaseMapper` 只用于最基础的单表按主键增删改查；其余查询全部写 XML，参数一律 `#{}` 绑定，动态排序走允许列表，禁止 `SELECT *`。
- 查询显式列名，禁止 `SELECT *`；分页用 MyBatis-Plus 分页插件（maxLimit=100）。
- 租户条件由 `common` 的 TenantLineHandler 统一注入，手写 SQL 前确认拦截器生效；平台级表在忽略表列表中声明。

## 七、Maven POM 规范（参考 flashmind/backend 的技术栈版本）

### 7.1 父 POM 骨架

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.5.16</version>
    <relativePath/>
</parent>

<groupId>com.teamcollab</groupId>
<artifactId>teamcollab</artifactId>
<version>0.0.1-SNAPSHOT</version>

<properties>
    <java.version>17</java.version>
    <mybatis-plus.version>3.5.7</mybatis-plus.version>
    <jjwt.version>0.11.5</jjwt.version>
</properties>

<modules>
    <module>teamcollab-common</module>
    <module>teamcollab-pojo</module>
    <module>teamcollab-service</module>
</modules>
```

### 7.2 版本管理原则（强制）

1. Spring Boot 官方管理的 starter（web / validation / security / data-redis / amqp / test / security-test / starter）**一律不写 `<version>`**，由父 POM 管理。
2. 父 POM 不管理的第三方库（MyBatis-Plus 3.5.7、JJWT 0.11.5）在 `<properties>` 定义版本，父 POM 的 `<dependencyManagement>` 引用，子模块只写 GAV。
3. MyBatis-Plus 必须用 Spring Boot 3 专用 starter：`mybatis-plus-spring-boot3-starter`，不能用普通的 boot starter。
4. JJWT 三件套 `jjwt-api` / `jjwt-impl` / `jjwt-jackson` 必须严格同版本 0.11.5；impl 建议 `runtime`。
5. 子模块之间用 `<dependency>` 按 service → pojo → common 单向引用，不循环依赖。
6. `spring-boot-maven-plugin` 配在需要可执行 jar 的 service 模块；common / pojo 不 repackage。
7. 依赖变更后跑 `mvn dependency:tree` 检查冲突；生产构建不依赖 SNAPSHOT 第三方库。

### 7.3 固定依赖清单

| 依赖 | 版本来源 | scope |
| --- | --- | --- |
| spring-boot-starter / web / validation | 父 POM | 默认 |
| lombok | 父 POM | `optional=true` |
| mybatis-plus-spring-boot3-starter | 3.5.7 显式 | 默认 |
| mysql-connector-j | 父 POM | `runtime` |
| spring-boot-starter-data-redis | 父 POM | 默认 |
| spring-boot-starter-security | 父 POM | 默认 |
| spring-boot-starter-amqp | 父 POM | 默认 |
| jjwt-api / jjwt-impl / jjwt-jackson | 0.11.5 显式 | api 默认 / impl runtime |
| spring-boot-starter-test / spring-security-test | 父 POM | `test` |

## 八、横切能力接入

### Spring Security + JWT
- 登录签发 access/refresh token，refresh token 存 Redis；配置放 `service/config`，拦截器放 `service/interceptor`。
- claim 只放 userId / tenantId / 权限版本，不放敏感信息；密码 BCrypt。
- Security 配置集中在 config，白名单路径集中定义，不放行的接口显式列出。

### Redis
- key 命名 `<业务>:<场景>:<标识>`，必须设 TTL；`common/context` 的 ThreadLocal 用完 remove。
- 缓存一致性"先更新库再删缓存"；分布式锁用 SETNX + 唯一值 + Lua 释放或 Redisson。

### RabbitMQ
- 通知、审计、异步解耦走事件；消息体带 `eventId` + `tenantId` + `businessId` 做幂等。
- 消费端先去重再处理，失败进重试队列，超限进死信队列；生产端 outbox 保证一致性。

### aspect / task / websocket
- `@AuditLog` 切面包住写操作，记录操作人、租户、参数摘要、结果；敏感参数脱敏。
- `@Scheduled` 任务在 `service/task`，配置开启调度，任务执行要可幂等、可监控。
- WebSocket 会话与用户/租户绑定，连接建立时校验 token，断线重连要恢复订阅。

## 九、常见坑

- MyBatis-Plus 逻辑删除 `isDeleted` 与数据库 `is_deleted` 映射一致。
- `LocalDateTime` JSON 格式统一 `yyyy-MM-dd HH:mm:ss`，前后端对齐；日期格式用 `yyyy` 不用 `YYYY`。
- Long 型 ID 返回前端用 `common/json` 的序列化器转字符串，避免精度丢失。
- 批量接口限制条数；导出走异步 + 分页。
- 横切包 `task` 与业务模块 `task` 同名，业务模块统一叫 `taskmodule`。

## 九、协作与闭环能力的固定写法

### 协同编辑（文档）

- 文档正文以块结构 `content_json` 为唯一真相，`content_md` / `content_html` 都是派生，服务端保存时生成。
- 协同用 **Yjs（CRDT）**，不用 OT；WS 走**二进制帧**（`y-protocols`），与群聊共用网关但 path 不同（`/ws/docs/{docId}`）。
- 服务端只转发与持久化：每 30 秒或每 200 次更新落一次库，静止 5 秒强制落盘；`awareness`（光标/昵称色）不落库。
- 提交更新前校验 `project:doc:edit`；只读成员可订阅不可提交。冲突由 CRDT 合并，**不返回 409**。

### 群聊

- **上行 REST、下行 WebSocket**：发送必须落库、幂等、写审计，WS 只推已落库消息；多实例用 Redis Pub/Sub。
- 客户端 `clientMsgId` + 唯一键去重；排序只认落库 id；断线用 `afterId` 补齐；WS 不可用降级 15s 轮询。

### 文件

- 后端只签预签名凭证，二进制不经应用服务器；路径 `tenant/{tid}/project/{pid}/file/{hash前2}/uuid.ext`。
- 秒传靠 `(project_id, file_hash)`；>20MB 走分片 init/part/complete；下载走 5 分钟签名 URL。

### 导出

- 一律异步：`POST /api/exports` 返回 `202` + taskId，落 `export_task`，完成后写通知；文件 7 天过期。
- 单次上限 10 万行，超限提示缩小范围；导出动作写 `operation_log`。

### 通知

- 文案只走 `notification_template`（支持 `${var}`），代码里不拼字符串。
- 发送前查 `notification_preference`；站内信不可退订，邮件/短信可退。
- 发送失败重试 3 次，仍失败置 `SKIPPED` 并记原因，不无限重试。

### 催收

- 按「订单 + 阶段」唯一（`uk_order_stage`），同一阶段只催一次；`PENDING/RUNNING` 必须有 `next_run_at`。
- 逾期 7 天仍失败则停服并通知客服；客户付款后未执行任务全部置 `DONE`。
