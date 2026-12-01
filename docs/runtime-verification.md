# 运行期实测报告

> 目的：把 `04-nosql.md` 里"设计上说能做到"的部分，用真实进程验证一遍，给出可复现的命令和原始数字。
> 环境：Windows 10 + Git Bash；**Redis 5.0.14.1**（微软分支，`D:\Develop\Redis`）；**MySQL 8.0.46**（临时实例，端口 3399）。
> 脚本：`scripts/redis-verify.sh`、`scripts/outbox-verify.sh`，均可重复执行。
> 结果：**Redis 23 项 PASS / Outbox 13 项 PASS，共 36 项全部通过**；RabbitMQ 因环境限制未实测，见 §4。

## 一、为什么只测这两块

| 组件 | 能否实测 | 结论 |
| --- | --- | --- |
| MySQL（索引、并发、约束） | 能 | 已测，见 `index-design.md` §7 与本文件 §3 |
| Redis（双实例、淘汰、Pub/Sub、幂等） | 能（本机有 5.0.14） | 已测，见 §2 |
| RabbitMQ（路由、死信、确认） | **不能** | 环境无 RabbitMQ/Erlang，Docker 不可用，免安装包下载被 SSL 拦截，见 §4 |
| MongoDB / Elasticsearch | 不能 | 未安装，且属二三期演进项 |

关键取舍：**MQ 里真正容易写错的不是中间件配置，而是 outbox 的取数并发**。中间件的路由与死信是配置问题，官方文档清楚；而"两个投递器实例同时扫表会不会重复发"是业务正确性问题。所以用 MySQL 真测后者，比装个 MQ 跑通路由更有价值。

## 二、Redis：23 项

启动方式（两个实例，策略不同）：

```bash
# cache：可淘汰，丢了能重建
redis-server --port 6380 --maxmemory 8mb --maxmemory-policy allkeys-lru --save "" --appendonly no

# state：不可淘汰，宁可写入报错也不静默丢
redis-server --port 6381 --maxmemory 8mb --maxmemory-policy noeviction --save "" --appendonly no
```

```bash
REDIS_CLI=/d/Develop/Redis/redis-cli bash scripts/redis-verify.sh
```

| 组 | 验证内容 | 结果 |
| --- | --- | --- |
| R1 | 双实例就绪；`maxmemory-policy` 分别为 `allkeys-lru` / `noeviction` | 4 PASS |
| R2 | RBAC 版本号 `INCR` 生效（0→1→2），且该 key **无 TTL**（不靠到期失效） | 2 PASS |
| R3 | 幂等键 `SET NX EX`：首次 OK、重复返回 nil、原值不被覆盖、TTL 86400 | 4 PASS |
| R4 | TTL 抖动：5 个 key 落在 3600±10%，取值分散（5 种） | 2 PASS |
| R5 | 击穿互斥：第一个请求拿到锁，并发请求拿不到 | 2 PASS |
| R6 | Pub/Sub 广播：`PUBSUB NUMSUB=2`，`PUBLISH` 返回 2 | 2 PASS |
| R7 | Pub/Sub 掉线即丢：无订阅者时 `PUBLISH` 返回 **0**，重连收不到历史 | 3 PASS |
| R8 | state 写满：`OOM command not allowed` 出现 **3311 次**，`evicted_keys=0` | 2 PASS |
| R9 | cache 写满：**无 OOM**，`evicted_keys=3311`，服务不中断 | 2 PASS |

### 2.1 三条结论值得单独说

**① `maxmemory-policy` 确实是实例级，不是 db 级。**
这是拆两个实例的直接依据。R8 与 R9 用同样的 9000 条 1KB 数据打到两个实例：state 报 3311 次 OOM 且零淘汰，cache 零 OOM 且淘汰 3311 条。同一份压力，两种行为——证明策略只能按实例配。

**② state 实例的"报错"是设计目标，不是故障。**
R8 里 3311 次写入失败看起来吓人，但这是对的：refresh token 写不进去，用户重新登录即可；如果静默淘汰，用户会在不知情的情况下被踢下线，且幂等键丢失会导致重复下单。**宁可让写入失败暴露出来，也不要静默丢数据。**

**③ Pub/Sub 的"丢消息"必须靠 afterId 补，不能靠 Pub/Sub 自己。**
R7 实测：没有订阅者时 `PUBLISH` 返回 0，消息直接消失，重连后拿不到。这就是 `collaboration-design.md` 里"断线重连按 `afterId` 拉增量"的原因。如果只依赖 Pub/Sub，实例重启那几秒的消息就永久丢了。

## 三、Outbox：13 项

```bash
MYSQL="mysql -h 127.0.0.1 -P 3399 -u root --default-character-set=utf8mb4" bash scripts/outbox-verify.sh
```

| 组 | 验证内容 | 结果 |
| --- | --- | --- |
| M1 | 造 10 条 `PENDING` 事件 | 1 PASS |
| M2 | **三个投递器并发取数**（`FOR UPDATE SKIP LOCKED`） | 5 PASS |
| M4 | 重复 `event_id` 被 `uk_event_id` 拦截 | 1 PASS |
| M5 | 未到 `next_retry_at` 的事件不被取走 | 1 PASS |
| M6 | 退避阶梯 `2^(n+1)`：2/4/8/16/32 秒 | 1 PASS |
| M7 | 状态机：成功置 `SENT` + `sent_at`；`retry_count>=5` 置 `DEAD`；二者不再被扫到 | 3 PASS |
| M8 | 8 天前的 `SENT` 记录可被清理任务识别 | 1 PASS |

### 3.1 并发取数是重点

三个 mysql 会话同时执行同一段取数 SQL，每个事务持锁 4 秒不提交：

```sql
START TRANSACTION;
SELECT id FROM outbox_event
 WHERE status='PENDING' AND (next_retry_at IS NULL OR next_retry_at <= NOW())
 ORDER BY id LIMIT 4 FOR UPDATE SKIP LOCKED;
DO SLEEP(4);
ROLLBACK;
```

实测输出：

```
实例A 取到: [51 52 53 54]
实例B 取到: [55 56 57 58]
实例C 取到: [59 60]
三次取数合计 10 条，恰好覆盖全部 10 条（不重不漏）
```

三个要点：

- **A 与 B 不重叠**：`SKIP LOCKED` 让 B 跳过 A 锁住的行，而不是等锁。如果用普通 `FOR UPDATE`，B 会阻塞到 A 提交，投递吞吐退化成单实例。
- **C 只拿到 2 条**，不是 0 也不是 4：说明锁是行级的，前 8 条被锁后剩下的仍可取，不会因为有人持锁就整表停摆。
- **合计恰好 10 条**：不重不漏，这是 outbox 的核心正确性。

### 3.2 一个坑：`SELECT SLEEP()` 会污染结果集

第一版脚本用 `SELECT SLEEP(4)` 维持事务，导致取数结果里混进一个 `4`，被误判成"实例 B 多取了一条"。改用 `DO SLEEP(4)`——`DO` 执行表达式但不返回结果集。这类问题在写测试脚本时很常见，记在这里避免复现。

## 四、未实测：RabbitMQ（环境限制）

尝试过的三条路径，全部失败，如实记录：

| 路径 | 结果 |
| --- | --- |
| Docker Desktop | **不可行**：当前非管理员（`IsAdmin: False`），且 `wsl.exe` 被沙箱安全策略硬阻止（提示明确"无法从此命令批准或绕过"，需用户到 安全中心 → 命令安全 → 程序黑名单 移除） |
| 官网 / GitHub Releases 直下 | **失败**：`curl` 报 SSL 连接错误（exit 35），GitHub Releases 走不通 |
| 国内镜像代理（ghfast.top、mirror.ghproxy.com） | **失败**：下载得到 4.3MB 文件，`zipfile` 校验为 "File is not a zip file"，非有效包 |

因此 MQ 的以下能力**只有设计，没有实测**：

| 未验证项 | 靠什么保证 |
| --- | --- |
| Exchange / Queue / Binding 路由 | RabbitMQ 官方能力，配置正确即生效；已给出完整声明清单 |
| publisher confirm | `spring.rabbitmq.publisher-confirm-type: correlated`，Spring 封装，行为确定 |
| 消费端 ack 与手动确认 | `acknowledge-mode: manual`，配置项 |
| 退避队列（TTL + DLX） | 标准用法；退避时长已用 M6 在数据层验证 |
| 死信队列 | 标准用法；`DEAD` 状态已用 M7 验证 |
| 单消费者保序 | `x-single-active-consumer=true`，broker 侧参数 |

**要不要补测**：需要能跑 Docker 或能下载 RabbitMQ Windows 包的环境。补测清单已写在 `dev-plan/line3-billing-collab.md` §2.9.1，共 9 条，届时照着勾。

## 五、这轮实测改了什么

实测不是走过场，反过来修正了三处设计：

| 发现 | 修正 |
| --- | --- |
| `SELECT SLEEP()` 污染结果集 | 脚本改用 `DO SLEEP()`；这也是写投递器测试的通用坑 |
| outbox 缺 `event_id`，消费端无幂等键 | schema 补 `event_id` + `uk_event_id` + `routing_key` + `sent_at`，状态加 `DEAD` |
| `task` 缺跨项目「我的任务」索引 | 补 `idx_assignee_status`，实测全表扫 5029 → 1429 行 |

## 六、复现方法

```bash
# 1) Redis（两个实例先起好）
REDIS_CLI=/d/Develop/Redis/redis-cli bash scripts/redis-verify.sh

# 2) Outbox（需要一个已建表的 MySQL）
mysql -h 127.0.0.1 -P 3399 -u root < database/01-schema.sql
MYSQL="mysql -h 127.0.0.1 -P 3399 -u root --default-character-set=utf8mb4" bash scripts/outbox-verify.sh
```

两个脚本都以 `ALL PASS` / `存在失败项` 结尾并设置退出码，可直接接 CI。

---

## 七、线 3 实时通道联调（群聊推送 + 通知落库）

### 7.1 环境与前提

| 依赖 | 是否必需 | 说明 |
| --- | --- | --- |
| MySQL | 必需 | `01-schema.sql` + `03-seed.sql` 已导入 |
| Redis | **必需** | 群聊广播靠 Pub/Sub 跨线程/跨实例；失效则推送链路断在这里 |
| RabbitMQ | 可缺 | 见 7.2 的 memory 模式；有 broker 时行为完全一致 |

### 7.2 MQ 的 memory 模式

本机没有 RabbitMQ 时，outbox 里的事件永远投不出去，群聊推送与站内信会停在
"已写入 outbox"这一步，功能看起来像坏的。为此加了进程内分发：

```yaml
teamcollab:
  mq:
    mode: ${MQ_MODE:rabbit}    # rabbit（默认）| memory
spring:
  rabbitmq:
    listener:
      simple:
        auto-startup: ${MQ_LISTENER_ENABLED:true}   # memory 模式置 false
```

- `LocalEventBus` 仅在 `mode=memory` 时装配，路由表与 `RabbitConfig` 的 Binding 一一对应
  （`*.notification.*` / `task.*.*` / `doc.*.*` / `chat.message.created` / `export.requested`）。
- 业务侧完全无感：仍然只写 outbox，仍由 `OutboxRelayJob` 驱动状态机（PENDING → SENT / 重试 → DEAD）。
- 语义差异只有一条：没有 broker 的持久化与 prefetch，进程挂掉时"已取出未处理"的事件会重投
  （幂等键保证不会重复生效）。
- 启用方式：`MQ_MODE=memory MQ_LISTENER_ENABLED=false`，或测试里用
  `@SpringBootTest(properties = {"teamcollab.mq.mode=memory", ...})`。

### 7.3 测试项与结果

`ChatRealtimeIT`（真实 HTTP 端口 + 真实 WebSocket 客户端 + 真实 Redis）：

| 用例 | 断言 |
| --- | --- |
| 无 token 握手 | 连接被拒（`ExecutionException`） |
| 两个客户端订阅同一频道 | REST 发送 → 落库 → outbox → 分发 → Redis → **两个客户端都收到 `MESSAGE` 帧** |
| 通知事件 | 写 outbox → 分发 → `NotifyListener` → 站内信落库，标题与模板一致 |

```bash
cd backend
DB_PASSWORD=*** mvn -pl teamcollab-service test -Dtest=ChatRealtimeIT
# Tests run: 3, Failures: 0, Errors: 0
```

### 7.4 联调修掉的两个真 bug

这两个都是"单元测试永远发现不了、只有跑真链路才会暴露"的问题：

| 问题 | 表现 | 修复 |
| --- | --- | --- |
| **outbox payload 双重编码** | `envelope.payload` 直接放 JSON 文本 → 消费端拿到的是 `"{\"a\":1}"` 字符串，`treeToValue` 抛 `no String-argument constructor`，`payload.hasNonNull("channelId")` 恒为 false | `OutboxService.envelope` 改为 `objectMapper.readTree(payload)` 后再放入；解析失败才退回字符串 |
| **WS 缓冲区 Bean 让 MOCK 测试起不来** | `ServletServerContainerFactoryBean` 在 `@SpringBootTest`（MOCK）下因缺少 `ServerContainer` 属性导致上下文加载失败，付款链路的 8 个用例整体变红 | 去掉容器级 Bean，改为建连时 `session.setTextMessageSizeLimit` / `setBinaryMessageSizeLimit` |

> 第一个问题影响面比群聊大：**MQ 模式下所有通知事件都会消费失败**（`NotifyListener` 依赖 payload 反序列化）。
> 它在此之前从未被发现，是因为没有一条测试真的把事件投递到消费者。
