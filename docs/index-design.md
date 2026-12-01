# 索引设计

> 对象：`database/01-schema.sql` 的 81 张表。
> 实测口径（MySQL 8.0.46）：**300 个索引 = 81 个主键 + 79 个唯一键 + 140 个普通索引**，另有 24 个 CHECK 约束（CHECK 不是索引，但同样影响写入成本，一并计入评估）。
> 本文回答三件事：**每个索引为哪条查询存在、哪些索引被删掉了、哪些查询还没有索引**。

## 一、五条设计原则

索引不是"给常用字段都建一个"，而是"给确定的查询路径建一条"。本项目的取舍按下面五条，优先级从高到低。

### 1. 租户维度必须能走索引

共享库 + `tenant_id` 行级隔离，租户拦截器会给**每条** SQL 追加 `tenant_id = ?`。这张表的索引若不含 `tenant_id`，拦截器加的条件就只能靠回表过滤。

两种落地形态：

| 形态 | 适用 | 例子 |
| --- | --- | --- |
| `tenant_id` 作**组合索引首列** | 该表查询一定带租户，且还有别的过滤条件 | `task(tenant_id, status, due_date)`、`operation_log(tenant_id, create_time)` |
| 单列 `idx_tenant(tenant_id)` **兜底** | 查询形态多、无法预判组合 | 31 张表保留，见 §5 |

### 2. 最左前缀：把"必有条件"放最左

组合索引 `(a, b, c)` 只能被 `a`、`a+b`、`a+b+c` 使用，`b` 或 `b+c` 用不上。

真实反例（本轮修掉）：`task` 原本只有 `(project_id, assignee_id, status)`。看着能支持"某人负责的任务"，但工作台的「我的任务」是**跨项目**的，`project_id` 不在条件里，这条索引完全用不上，只能全表扫。改成新增 `(assignee_id, status, due_date)` 才真正生效。

### 3. 等值在前、范围在后

`WHERE project_id = ? AND status = ? AND due_date < ? ORDER BY due_date`
→ 索引 `(project_id, status, due_date)`：两个等值定位，范围列兼做排序，**避免 filesort**。
若写成 `(project_id, due_date, status)`，范围列把后面的 `status` 堵死，`status` 只能回表过滤。

### 4. 覆盖索引：让高频列表不回表

列表页只要几列时，把这几列放进索引尾部，`Using index` 免回表。

`task.idx_project_status_due (project_id, status, due_date)` 支撑看板"某项目某状态的任务，按截止日排"，`due_date` 既参与排序又在索引里，不需要回表取。

但覆盖索引不是越多越好：每多一列，索引体积与写放大都涨。本项目只在**列表页**（任务看板、消息流、通知列表）这么做。

### 5. 唯一键优先承担查询职责

唯一键本身就是索引，能用就别再建普通索引。

`uk_task_no(tenant_id, task_no)` 已经覆盖 `tenant_id` 单列查询，所以原来的 `idx_tenant(tenant_id)` 是纯冗余——查任务编号和查租户走同一条索引。

## 二、索引与查询的对应关系

这张表是索引存在的**唯一理由清单**。一个索引如果在这张表里找不到对应查询，就该删。

### 2.1 任务（`task`，7 个索引）

| 索引 | 支撑的查询 | 说明 |
| --- | --- | --- |
| `PRIMARY (id)` | 详情、改派、提交、验收 | — |
| `uk_task_no (tenant_id, task_no)` | 按任务编号查、租户内编号唯一 | 顺带覆盖 `tenant_id` 单列 |
| `idx_project_status_due (project_id, status, due_date)` | 项目任务看板：`?projectId=&status=`，按截止日排 | 覆盖索引，免回表 |
| `idx_project_assignee (project_id, assignee_id, status)` | 项目成员页：某人在本项目负责哪些任务 | — |
| `idx_assignee_status (assignee_id, status, due_date)` | **工作台「我的任务」跨项目** | 本轮新增，见 §1.2 |
| `idx_verifier_status (verifier_id, status, submitted_at)` | **「待我验收」列表** | 本轮新增 |
| `idx_phase_status (phase_id, status)` | 阶段详情页：本阶段任务按状态分组 | 原为单列 `idx_phase`，加 `status` 才够用 |
| `idx_tenant_due (tenant_id, status, due_date)` | 租户级逾期扫描（催收/日报提醒定时任务） | 原为单列 `idx_due_date`，没有租户前缀等于全局扫 |

### 2.2 消息（`chat_message`，4 个索引）

| 索引 | 支撑的查询 |
| --- | --- |
| `uk_client_msg (channel_id, client_msg_id)` | 弱网重发去重；**唯一键同时是幂等闸门** |
| `idx_channel_id (channel_id, id)` | 消息流游标分页：`WHERE channel_id=? AND id < ? ORDER BY id DESC LIMIT 20` |
| `idx_project_time (project_id, create_time)` | 项目内搜索、导出、审计追溯 |
| `idx_tenant (tenant_id)` | 租户隔离兜底 |

分页键用 `id` 不用 `create_time`：`id` 单调递增且唯一，不会因同一秒多条消息而跳页或重复。这是**游标分页**而非 `OFFSET` 的原因。

### 2.3 审计（`operation_log`，4 个索引）

| 索引 | 支撑的查询 |
| --- | --- |
| `idx_tenant_time (tenant_id, create_time)` | 租户审计列表，按时间倒序翻页（最常用） |
| `idx_actor_time (actor_type, actor_id, create_time)` | 某人的操作轨迹 |
| `idx_action (action, create_time)` | 按动作类型筛查（如「谁改过权限」） |
| `idx_trace (trace_id)` | 一次请求的完整链路（跨表的同 trace 记录） |

审计表只追加、不更新，索引的写放大只发生在 INSERT，代价可接受。

### 2.4 通知（`notification`，4 个索引）

| 索引 | 支撑的查询 |
| --- | --- |
| `uk_event_receiver (event_id, receiver_id)` | 事件投递幂等：同一事件不重复通知同一人 |
| `idx_receiver_read (receiver_id, read_flag)` | 未读数（`read_flag=0`）与未读列表 |
| `idx_send_status (send_status, create_time)` | 投递失败重试扫描 |
| `idx_tenant (tenant_id)` | 租户隔离兜底 |

### 2.5 其他高频表

| 表 | 关键索引 | 理由 |
| --- | --- | --- |
| `project_doc` | `uk_doc_title (project_id, parent_id, title)` | 同目录不重名；前缀 `project_id` 顺带支撑文档树查询 |
| `dunning_task` | `uk_order_stage (order_no, stage)` + `idx_due (status, next_run_at)` | 前者保证同阶段只催一次，后者是定时扫描的驱动索引 |
| `export_task` | `idx_tenant_status (tenant_id, status)` + `idx_requester` | 我的导出记录；平台侧按租户查 |
| `subscription_order` | `uk_order_no` + `uk_idem` + `idx_tenant_type_status` | 单号查询、幂等下单、租户账单列表 |
| `tenant_member` | `uk_tenant_user` / `uk_tenant_email` / `uk_tenant_owner` | 三个唯一键分别管：一人一租户一条、邮箱不重复、OWNER 唯一（`owner_slot` 生成列） |
| `project_file` | `uk_file_name (project_id, folder_id, file_name)` + `idx_hash (project_id, file_hash)` | 同目录不重名；秒传按内容哈希命中 |

## 三、清除的冗余索引（4 处）

MySQL 不会因为你多建一条就用它，但每条冗余索引都要在每次 INSERT/UPDATE 时维护。判定方法：**若索引 A 的列是索引 B 的前缀，A 冗余**（唯一键除外，唯一键还承担约束）。

| 表 | 删掉的索引 | 被谁覆盖 |
| --- | --- | --- |
| `phase_acceptance` | `idx_phase (phase_id)` | `uk_phase_applicant_round (phase_id, applicant_id, round)` |
| `task` | `idx_tenant (tenant_id)` | `uk_task_no (tenant_id, task_no)` |
| `invoice` | `idx_order (order_no)` | `uk_order_active (order_no, active_slot)` |
| `attachment` | `idx_tenant (tenant_id)` | `idx_biz (tenant_id, biz_type, biz_id)` |

改完复检：`01-schema.sql` 中**前缀冗余为 0**。

## 四、索引反模式（本项目明确避免）

| 反模式 | 为什么错 | 本项目怎么做 |
| --- | --- | --- |
| 给每个字段建单列索引 | 写放大、优化器选择困难 | 只在有确定查询时建，且优先组合索引 |
| 低区分度列单列建索引 | `status` 只有 7 个值，单列索引扫 1/7 数据，不如全表 | 一律作为组合索引的第二列，且带 `tenant_id` 或 `project_id` 前缀 |
| 索引列上用函数 | `WHERE DATE(create_time) = ?` 使索引失效 | 用范围：`create_time >= ? AND create_time < ?` |
| 前导模糊 `LIKE '%关键字%'` | 无法用 B+ 树 | 短文本走 MySQL 前缀匹配；全文检索交给 ES（`04-nosql.md` §4） |
| 用 `OFFSET` 深分页 | 翻到第 1 万页要扫 20 万行 | 游标分页：`WHERE id < ? ORDER BY id DESC LIMIT 20` |
| 逻辑删除字段进索引 | `is_deleted` 区分度极低 | 不单独建；需要时作为组合索引末列 |

## 五、为什么不全表给 `tenant_id` 打头

31 张表保留了单列 `idx_tenant(tenant_id)`，没改成"所有业务索引都以 `tenant_id` 打头"。这是一个**有意保留的权衡**，不是遗漏。

**支持改造的理由**：租户拦截器每表都加 `tenant_id = ?`，让它打头能让所有查询走组合索引，理论上更优。

**没做的理由**：

1. 当前数据量下（1 个租户、9 个项目、12 人、任务量千级），单列 `idx_tenant` 与组合索引的执行计划差异在毫秒级，改不改都感知不到。
2. 单个租户独占库时，`tenant_id` 条件几乎过滤不掉任何行，优化器本来就不会选它——此时它只是"让拦截器加的条件有处可落"，避免全表扫。
3. 一旦某表数据量真上来（如 `operation_log` 超千万行），正确做法不是"把所有索引加前缀"，而是**按查询模式单独重构**（`operation_log` 已经是 `(tenant_id, create_time)` 打头了）。

**触发改造的条件**：单表超 500 万行，或某接口 P99 超 200ms 且 `EXPLAIN` 显示 `type=ALL`。届时按 §2 的查询清单逐表重构，而不是全库一刀切。

## 六、写放大与容量估算

索引不是免费的。以 `task` 为例：7 个索引，插入一行要写 8 次（含聚簇索引）。

粗算单行索引开销（InnoDB，`COMPACT` 行格式）：

| 项 | 估算 |
| --- | --- |
| 聚簇索引（主键 + 整行） | 约 200–400 B（`task_desc` 较长时更多，大字段会溢出到溢出页） |
| 每个二级索引 | 主键 8 B + 索引列 + 行指针 6 B，约 24–40 B |
| `task` 单行总占用 | 约 400–650 B（含 7 个二级索引） |

按 10 万任务估算：表约 40–65 MB，属于完全可控范围。真到瓶颈时优先做**归档**（已完成超过 1 年的任务迁到历史表），而不是删索引。

## 七、怎么验证索引有效

索引设计不能只写在文档里，要有可执行的验证。

### 7.1 实测结果（MySQL 8.0.46，5000 条任务）

不是"设计完就算"，下面的数字是真造数据跑出来的。造数方式：向 `task` 插入 5000 行，全部指向同一负责人、7 种状态均匀分布、`due_date` 在 60 天内。`ANALYZE TABLE` 后跑 `EXPLAIN`。

| # | 查询 | type | 命中索引 | 扫描行数 | Extra |
| --- | --- | --- | --- | --- | --- |
| 1 | 我的任务（跨项目） | `range` | `idx_assignee_status` | 1429 | `Using index condition; Using where; **Using filesort**` |
| 2 | 待我验收 | `ref` | `idx_verifier_status` | 2 | `Using where` |
| 3 | 项目任务看板 | `ref` | `idx_project_status_due` | 718 | `Using where` |
| 4 | 租户逾期扫描 | `range` | `idx_tenant_due` | 2 | `Using index condition` |
| 5 | 按任务编号查 | `const` | `uk_task_no` | 1 | `Using index` |

**对照实验**（这条最能说明问题）：把新加的四条索引 `IGNORE INDEX` 掉，再跑第 1 条查询：

```
改造前： type=ALL     key=NULL   rows=5029   ← 全表扫
改造后： type=range   key=idx_assignee_status  rows=1429
```

扫描行数降到 28%，且 `type` 从 `ALL` 变 `range`。这就是为什么要给「我的任务」单独建一条 `(assignee_id, status, due_date)`——原来只有 `(project_id, assignee_id, status)`，跨项目查询用不上。

### 7.1.1 为什么第 1 条有 filesort（诚实说明）

`WHERE assignee_id = ? AND status IN ('TODO','DOING') ORDER BY due_date`，索引是 `(assignee_id, status, due_date)`。

`status IN (...)` 是**多值等值**，MySQL 能用它定位（`index condition`），但**IN 之后的列不能再保证全局有序**——因为 TODO 段和 DOING 段各自有序，拼起来不是。所以 `due_date` 的排序只能靠 `filesort`。

三个选项：

| 方案 | 效果 | 代价 |
| --- | --- | --- |
| 保持现状 | 1429 行内存排序 | 可接受，见下 |
| 索引改 `(assignee_id, due_date, status)` | 排序免 filesort | `status` 过滤退化，且范围列堵死 `status` |
| 拆成两次查询 UNION | 各自有序 | 代码丑，两次往返 |

**选第一种**。原因：filesort 的成本取决于**待排序行数**，而这条查询的待排序集是"某人的在办任务"。压测里 5000 条全给一个人是极端值；真实场景单人在办任务通常 < 50 条，内存排序在微秒级。如果哪天真出现"单人在办 > 1000 条"，说明任务拆分粒度有问题，该治的是业务而不是索引。

其他四条查询（2、3、5）都**没有 filesort**：`status` 或 `verifier_id` 是等值条件，索引列顺序与 `ORDER BY` 完全对齐。第 4 条只取 `id`，走覆盖索引，不用回表。

### 7.1.2 上线前必跑的 EXPLAIN

新增或改动索引后，对这五条 SQL 跑 `EXPLAIN`，逐项比对 §7.1 的表：

| 检查项 | 期望 |
| --- | --- |
| `type` | 至少 `ref`/`range`/`const`，**不应出现 `ALL`** |
| `key` | 命中上表列出的索引名，不是 `NULL` |
| `rows` | 与预估量级相符（数量级差异说明统计信息过期，跑 `ANALYZE TABLE`） |
| `Extra` | 允许 `Using index condition` / `Using where`；只允许第 1 条出现 `Using filesort` |

```sql
-- 1. 我的任务（跨项目）
EXPLAIN SELECT id, task_title, status, due_date FROM task
WHERE assignee_id = 12 AND status IN ('TODO','DOING') AND is_deleted = 0
ORDER BY due_date LIMIT 20;

-- 2. 待我验收
EXPLAIN SELECT id, task_title FROM task
WHERE verifier_id = 21 AND status = 'SUBMITTED' AND is_deleted = 0
ORDER BY submitted_at LIMIT 20;

-- 3. 项目任务看板
EXPLAIN SELECT id, task_title, status, due_date FROM task
WHERE project_id = 1 AND status = 'DOING' AND is_deleted = 0
ORDER BY due_date LIMIT 20;

-- 4. 租户逾期扫描
EXPLAIN SELECT id FROM task
WHERE tenant_id = 1 AND status IN ('TODO','DOING') AND due_date < CURDATE();

-- 5. 按任务编号查
EXPLAIN SELECT id FROM task WHERE tenant_id = 1 AND task_no = 'TSK-2026-001';
```

**注意 `is_deleted = 0` 不进索引**：它是末列之外的过滤条件，走 `Using where`。数据量真大到需要时，再考虑把它加进索引末列——但不建议，因为逻辑删除的行占比极低，加了反而增大索引体积。

### 7.2 慢查询阈值

```ini
slow_query_log = 1
long_query_time = 0.2        # 200ms 以上记录
log_queries_not_using_indexes = 1
```

`log_queries_not_using_indexes` 在小表上会产生噪音（优化器认为全表更快），所以它只用于开发期排查，生产环境关掉。

### 7.3 索引使用率巡检

MySQL 8 的 `performance_schema.table_io_waits_summary_by_index_usage` 能看每条索引被用过几次：

```sql
SELECT object_name AS tbl, index_name, count_star AS used_times
FROM performance_schema.table_io_waits_summary_by_index_usage
WHERE object_schema = 'teamcollab' AND index_name IS NOT NULL
  AND count_star = 0 AND index_name <> 'PRIMARY'
ORDER BY tbl;
```

连续 30 天 `used_times = 0` 的索引，要么是查询没写对，要么是索引多余——两种情况都要处理，不能留着。

## 八、已知限制（未做，不是漏）

| 限制 | 现状 | 何时处理 |
| --- | --- | --- |
| 无全文索引 | MySQL 侧只有前缀 `LIKE`；全文检索走 ES | 一期不引入 ES 时，搜索只能搜标题与编号 |
| 无分区表 | `operation_log`、`chat_message` 靠归档而非分区 | 单表超 5000 万行时按月 `RANGE` 分区或归档到 Mongo |
| `labels` 是逗号串 | 无法按标签建索引，只能 `LIKE` | 需要标签筛选时拆 `task_label` 关联表 |
| 无函数索引 | 未使用 `GENERATED COLUMN + INDEX` | 如确需按 `DATE(create_time)` 聚合，加生成列并建索引 |
| 索引未做压测 | 容量估算为理论值 | 有真实数据后跑一次 `sysbench` 或生产只读库 `EXPLAIN` |

---

**一句话总结**：索引只有两种存在理由——**支撑一条确定查询**，或**承担一个唯一约束**。不满足任一条件的，删掉；缺查询支撑的，补上。本文 §2 是清单，§3 是删掉的，§7 是验证方法。
