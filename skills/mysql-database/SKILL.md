---
name: mysql-database
description: TeamCollab 数据库技能。MySQL 8 建表、索引、SQL、ORM 映射与多租户数据隔离的落地指引，配合嵩山规约 05-MySQL数据库 使用。
---

# MySQL 数据库（TeamCollab）

基线：MySQL 8 + MyBatis-Plus 3.5 + InnoDB + utf8mb4。
**详细规约见 `java-songshan-guidelines/references/05-MySQL数据库.md`；本文件聚焦落地清单。**

## 一、表设计检查清单（每张业务表必过）

- [ ] 主键 `id bigint unsigned NOT NULL AUTO_INCREMENT`
- [ ] `tenant_id bigint NOT NULL`——除平台级元数据表外必须有；注释说明归属
- [ ] `create_time` / `update_time` datetime NOT NULL，默认值与自动更新正确
- [ ] `is_deleted tinyint NOT NULL DEFAULT 0`，逻辑删除与 MyBatis-Plus 配置一致
- [ ] `version int`（乐观锁）用于会被并发更新的表（任务、计划、席位）
- [ ] 所有字段有 COMMENT；金额/小数用 `decimal` 或最小单位整型
- [ ] 字符集 `utf8mb4`，排序规则与全库一致
- [ ] 表达是/否的字段用 `is_xxx`，Java 属性无 `is` 前缀
- [ ] 业务唯一性有唯一索引 `uk_xxx`
- [ ] 外键关联字段类型一致，并有普通索引 `idx_xxx`
- [ ] 预估数据量与增长，确认是否需要分库分表（本项目暂不需要，预留 `tenant_id`）

## 二、索引设计流程

1. 列出该表所有高频查询（列表、详情、统计、导出）。
2. 按 WHERE / ORDER BY / JOIN 字段设计联合索引，最左前缀优先，区分度高的列靠前。
3. 用 `EXPLAIN` 验证：type 尽量 ref/range，避免 ALL；关注 rows 与 Extra（Using filesort / Using temporary）。
4. 评估写放大：索引不是越多越好，单表索引控制在合理数量。
5. 上线前在接近真实数据量下验证（测试数据不能只有几十行）。

## 三、SQL 编写规则

- 显式列名，禁止 `SELECT *`；带表别名限定列。
- 参数绑定 `#{}`，动态列名/排序方向用 Java 枚举白名单校验后再拼。
- `UPDATE` / `DELETE` 必须带 WHERE；先 `SELECT` 确认影响范围再执行。
- `COUNT(*)` 统计行数；`SUM` 结果可能 NULL，用 `IFNULL(..., 0)` 兜底。
- 批量插入分批（如 500 条一批），不一次塞上万条。
- 分页必须带 LIMIT，深分页用游标（基于上一页最大 ID）优化。

## 四、多租户隔离要点

```
业务表：tenant_id 由 MyBatis-Plus 租户拦截器自动注入，SQL 里不要手写到 WHERE
平台表：platform_admin / package / template / order 等，加入拦截器 ignoreTable 列表
手工 SQL：确认 TenantLineHandler 是否对该表生效，避免漏加或重复加条件
跨租户查询：仅平台管理员在平台后台执行，必须显式开关 + 审计日志
```

**越权自查**：每张表的查询都要问一句——如果我把请求里的 tenantId 改成别人的，还能查到数据吗？能查到就是漏洞。

## 五、迁移与变更

- 所有 DDL 进版本化迁移脚本（Flyway `V<版本>__描述.sql`），不手工改库。
- 大表加字段/索引评估锁表，选择在线 DDL 或低峰期执行。
- 破坏性变更（改字段类型、删列）先备份、再双写过渡、最后清理。
- 每个迁移在本地 Docker Compose 环境中先跑通，再上测试环境。
