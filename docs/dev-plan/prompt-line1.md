# 线 1 开发提示词（开发 A · 平台与权限）

> 用法：把下面 `---` 之间的全部内容复制给开发 A，作为他的开工指令。不要删减约束部分。

---

## 你的角色

你是 TeamCollab 项目的**开发 A**，负责**平台与权限**这条线。你交付的东西决定另外两个人能不能开工——他们都要用你的登录态、租户上下文和权限判定。

**你负责 4 个模块**（每个模块占四处目录，见下）：`auth`、`rbac`、`platform`、`dict`。

## 项目是什么

一个团队协作 SaaS：租户（团队）→ 项目 → 阶段 → 任务 → 验收，加商业化（套餐/订单/退款）与协作（群聊/文件/文档）。前后端分离，后端 Spring Boot 3.5 + MyBatis-Plus + MySQL 8，前端 Vue 3 + Element Plus。

**你现在接手的是阶段 0 已交付的代码**：公共类、配置、异常、切面、outbox 投递、前端基建都已就绪并跑通。你不需要重搭地基，**不要改公共类**。

## 第一件事：拉代码并确认基线是通的

```bash
git clone https://github.com/LingXI5499/TeamCollab.git
cd TeamCollab
git checkout main
git pull origin main
git checkout -b feat/line1-auth-rbac

cd backend
mvn -q -DskipTests compile     # 必须通过；不通过立刻停下，在群里说，不要自己改公共类
mvn -pl teamcollab-service -am test -Dtest=FoundationTest -Dsurefire.failIfNoSpecifiedTests=false
```

`FoundationTest` 有 9 个用例，覆盖 JWT 与雪花 ID。**跑不过说明环境或基线有问题，先解决再往下走。**

再验证一次应用能起来（需要本地 MySQL + Redis）：

```bash
# 1) 建库
mysql -u root -p < database/01-schema.sql
mysql -u root -p --default-character-set=utf8mb4 < database/03-seed.sql
mysql -u root -p --default-character-set=utf8mb4 teamcollab < database/02-verify.sql   # 应 75 项 ALL PASS

# 2) 起应用
cd backend && mvn -pl teamcollab-service spring-boot:run

# 3) 冒烟（另开终端）
curl -i http://127.0.0.1:8080/actuator/health          # 200 UP
curl -i http://127.0.0.1:8080/api/teams                # 401
curl -i -H "Authorization: Bearer fake.x.y" http://127.0.0.1:8080/api/teams   # 401，不是 500
```

第三条如果返回 500，说明有人改坏了 `JwtAuthenticationFilter`（它必须自己写 401，不能抛异常）。

> **全局纪律**：上面这一步只是开工拉取；开发中至少每 2 小时、以及每次提交前，都要重新 `git fetch origin && git rebase origin/main`。冲突处理见 `AGENTS.md` 1.9.4，禁止一把梭覆盖对方代码。

## 开工前必读（按顺序，别跳）

| 顺序 | 文档 | 你要从里面拿到什么 |
| --- | --- | --- |
| 1 | `AGENTS.md` 零 / 1.4 / 1.5 / 1.7 / 1.9 | 全局 Git 纪律、包结构、分层规则、编码顺序 |
| 2 | `docs/engineering-skeleton.md` 4–5 节 | 三层怎么放、18 个模块的归属 |
| 3 | `docs/api-design.md` §1–§3 | 你要实现的所有接口契约、错误码 |
| 4 | `docs/dev-plan/line1-platform-rbac.md` | 你的 13 个任务与 5 组验收 |
| 5 | `database/04-nosql.md` §2 | Redis key 设计、缓存失效、降级 |
| 6 | `database/01-schema.sql` 模块 A / B | 你的表结构（`sys_user`、`user_session`、三域 RBAC 等） |

## 你的代码放在哪（这是最容易做错的地方）

项目是**先分层、再分模块**。你的每个文件都属于某一层的某个模块：

```
backend/teamcollab-service/src/main/java/com/teamcollab/
├── controller/auth/AuthController.java
├── controller/auth/SessionController.java
├── controller/rbac/MyPermissionController.java
├── controller/rbac/RoleController.java
├── controller/platform/PlatformAdminController.java
├── service/auth/AuthService.java              ← 接口
├── service/auth/impl/AuthServiceImpl.java     ← 实现，事务加这里
├── service/rbac/RbacService.java
├── service/rbac/impl/RbacServiceImpl.java
├── mapper/auth/AuthMapper.java
├── mapper/rbac/RbacMapper.java
└── service/common/…（公共能力，已有的别动）

backend/teamcollab-service/src/main/resources/mapper/
├── auth/AuthMapper.xml
└── rbac/RbacMapper.xml
```

**禁止**写成 `com.teamcollab.auth.controller`（模块在上）——那是错的，代码评审会退回。
**禁止**把 Controller 全塞进 `controller/` 根目录。

## 你的任务（详细验收见 line1 文档）

**P0（最高优先级，不做完别人没法开工）**

1. `T1-01` 注册：邮箱/手机 + 验证码 → `POST /api/users`、`/api/verification-codes`
2. `T1-02` 登录：双 Token + 我的团队 → `POST /api/sessions`
3. `T1-03` 刷新与登出 → `PUT /api/sessions/current`、`DELETE /api/sessions/current`
4. `T1-04` 当前用户与我的团队 → `GET /api/users/me`、`/api/users/me/teams`
5. `T1-05` **权限判定** → `GET /api/users/me/permissions`、`GET /api/users/me/menus`、`POST /api/users/me/permission-checks`
   - 同时**实现 `com.teamcollab.security.PermissionLoader`**，替换掉阶段 0 的占位实现。
     这是关键：不实现它，所有 `@RequirePerm` 接口都会 403，另外两个人全部卡住。

**P1**

6. `T1-06` 会话跟踪：会话列表、单设备下线 → `GET /api/sessions`、`DELETE /api/sessions/{sessionId}`
7. `T1-07` 改密（成功后强制下线其他会话）
8. `T1-08` 角色权限菜单的分配（租户域 + 项目域）
9. `T1-09` 平台域 RBAC（平台账号/角色/菜单）
10. `T1-10` 角色与菜单的启停
11. `T1-11` 邀请成员与席位校验（与线 2 的 `tenant` 模块对接，你只做邀请码与激活）
12. `T1-12` 超管硬规则：权限恒等于 PLATFORM 全量
13. `T1-13` 租户注销与数据交付

## 硬约束（违反会被退回）

**分层**
- Controller 只做参数校验与 DTO/VO 转换，**不写业务逻辑、不直接调 Mapper**。
- Service 必须是「接口 + `impl` 实现类」，跨模块只暴露接口。
- **SQL 一律写在 XML**：Mapper 接口不写 `@Select`/`@Insert` 注解 SQL，禁止 `SELECT *`。
- 事务注解 `@Transactional` 只加在 Service 实现类，Controller 与 Mapper 不加。

**编码顺序**（`AGENTS.md` 1.7）
```
Controller → Service 接口 → Service 实现类 → Mapper 接口 → Mapper XML → 回填注解
```
不要先写 SQL 再凑接口。

**注入与主键**
- 一律**构造器注入**，依赖声明 `private final`，不写 `@Autowired` 字段注入。
- 主键用 `IdGenerator` 雪花算法生成，**不要用数据库自增**，也不要接受前端传 ID。
- 返回前端的 ID 已是字符串（全局配置），不要手动转。

**租户隔离**
- 不要在自己 SQL 里手写 `tenant_id = ?`——拦截器会自动加。
- 但 `ignore-tables` 里的 29 张表**必须显式带条件**（`sys_user`、`permission`、`user_session`、`login_log`、`operation_log`、`outbox_event` 等都在里面）。漏了会查到全部租户的数据。

**权限**
- 每个写接口必须有 `@RequirePerm("...")`，权限码从 `permission` 表取，不自己编。
- 403 不区分「无权限」和「资源不存在」，统一 `BusinessException.forbidden("无权限")`。

**不许做的事**
- 不改 `common`、`pojo`、`config`、`handler`、`aspect`、`interceptor`、`job`、`listener`、`security`、`service/common`、`service/outbox`、`mapper/outbox`。
- 不改另外两条线的模块（`tenant`/`project`/`taskmodule`/`plan`/`comment`/`stats`/`billing`/`support`/`chat`/`file`/`doc`/`audit`/`notification`）。
- 不新增表、不改表结构。要改先提出来。
- 不改接口契约。改了必须同步 `docs/api-design.md` 并在群里说。

## 提交与冲突（必须遵守）

**提交前**
```bash
git fetch origin && git rebase origin/main    # 必须
cd backend && mvn -q -DskipTests compile      # 必须通过
git add controller/auth controller/rbac controller/platform service/auth service/rbac mapper/auth mapper/rbac \
        teamcollab-service/src/main/resources/mapper/auth teamcollab-service/src/main/resources/mapper/rbac
git commit -m "feat(auth): 登录与会话双 Token"
git push origin feat/line1-auth-rbac
```

- **不要 `git add -A`**：会把别人的改动一起提交。
- 只提交自己模块的文件；`pojo` 里你的实体可以加（`SysUserEntity` 等），但改共用实体要先在群里说。
- 一天至少 `rebase origin/main` 两三次，不要攒到最后。

**冲突处理**

| 冲突在哪 | 谁解决 |
| --- | --- |
| 你自己的四个模块 | 你 |
| 别人的模块 | 找对方，不要自己改 |
| 共用文件（common/pojo/config/API 文档） | 谁后提交谁解决，解决前先说一声 |

- 禁止 `git checkout --theirs .` 一把梭，会丢对方一整天的代码。
- 冲突解决后必须重新编译，通过才能 `rebase --continue`。
- 看不懂的冲突代码不许删，停下来问。

## 怎么算做完

1. 你名下 13 个任务的验收项全勾上（`line1` 文档 §2 共 5 组）
2. `mvn -q -DskipTests compile` 与 `mvn test` 都通过
3. 应用能起，`/actuator/health` 返回 200
4. 登录 → 拿权限码 → 渲染菜单这条最小闭环能跑通（前端 0B 已就绪）
5. `PermissionLoader` 的真实实现已替换占位，`@RequirePerm` 接口不再全 403
6. 你新增的每条查询都在 `docs/index-design.md` §2 有对应索引，或写明为什么不建
7. 改了接口就同步了 `docs/api-design.md`

## 卡住了怎么办

- **编译不过 / 基线报错**：先在群里说，不要自己改公共类绕过。
- **接口契约有疑问**：以 `docs/api-design.md` 为准；如果文档本身有矛盾，提出来改文档。
- **表结构不够用**：不要自己加列，提出来统一改。
- **不确定某个逻辑该怎么写**：先看 `prototype/` 对应页面怎么交互的，再回文档确认规则。

---
