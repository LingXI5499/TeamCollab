# V1.3 运行手册（草案）

> 适用：本地/演示环境。生产环境需补 TLS、密钥管理、备份加密、监控告警、合规审查。
> 前置：JDK 17、Maven 3.9、Node 20、Docker Compose、MySQL 8.0.16+、Redis 7、RabbitMQ 3.13。

## 1. 首次启动

```bash
# 1) 基础设施
docker compose up -d mysql redis rabbitmq

# 2) 数据库：schema → V1.3 迁移 → 种子
mysql -uroot -p teamcollab < database/schema/01-platform.sql
mysql -uroot -p teamcollab < database/schema/02-tenant.sql
mysql -uroot -p teamcollab < database/schema/03-project-rbac.sql
mysql -uroot -p teamcollab < database/schema/04-business.sql
mysql -uroot -p teamcollab < database/schema/05-collaboration.sql
mysql -uroot -p teamcollab < database/migration/V1.3__business_loop.sql
mysql -uroot -p teamcollab < database/init/01-seed-platform.sql
mysql -uroot -p teamcollab < database/init/02-seed-template.sql
mysql -uroot -p teamcollab < database/init/03-seed-permissions-v1.3.sql
mysql -uroot -p teamcollab < database/init/04-seed-template-v1.3.sql

# 3) 后端
cd backend && mvn -q -DskipTests spring-boot:run

# 4) 前端
cd frontend && npm i && npm run dev
```

## 2. 迁移前检查（旧库）

```sql
-- 重复日计划
SELECT member_id, plan_date, COUNT(*) FROM daily_plan GROUP BY member_id, plan_date HAVING COUNT(*) > 1;
-- 重复成员邮箱
SELECT tenant_id, email, COUNT(*) FROM tenant_member GROUP BY tenant_id, email HAVING COUNT(*) > 1;
-- 重复项目角色权限
SELECT role_id, permission_id, COUNT(*) FROM project_role_permission GROUP BY role_id, permission_id HAVING COUNT(*) > 1;
```

先清理/合并重复，再执行迁移中的 `[PRECHECK]` 唯一键。**不要**在未备份的库上直接跑。

## 3. 回滚

- 代码回滚：上一版 jar/前端产物；数据库**不回滚**（additive 迁移不删旧表/旧字段）。
- 新表可保留；旧代码不读新表即可。
- 若必须回滚 schema：先导出新表数据，再按迁移逆序 drop 新表；旧表新增字段保留（默认值兼容）。
- 回滚后必须重跑 `09-acceptance-tests.md` 的 T01/T24/T25。

## 4. 备份与恢复

| 对象 | 频率 | 方式 | 保留 |
| --- | --- | --- | --- |
| MySQL | 每日全量 + binlog | `mysqldump --single-transaction` | 7 天热 + 30 天冷 |
| Redis | 不备份（可重建） | — | — |
| RabbitMQ | 不备份（可重放） | — | — |
| 对象存储 | 按桶策略 | 版本化 + 跨区复制 | 30 天 |
| 审计日志 | 每月归档 | 导出 + 哈希校验 | 3 年 |

恢复演练：每季度一次，恢复到独立库，跑 T24/T25 + 登录/项目/任务冒烟。

## 5. 监控与告警（最小）

- 后端：`/actuator/health`、JVM、HTTP 5xx、P95、连接池。
- MySQL：慢查询、连接数、主从延迟。
- Redis：内存、命中率、evicted。
- RabbitMQ：队列积压、DLQ、消费者数。
- 业务：支付回调失败、退款 FAILED、权益授予 RETRY、工单 SLA OVERDUE、租户 PAST_DUE。
- 告警通道：邮件/企业微信；P0 5 分钟未恢复升级超管。

## 6. 常见故障

| 现象 | 排查 | 处理 |
| --- | --- | --- |
| 支付成功但权益未生效 | 订单是否 PAID、`grant_status`、outbox | 重试授予；>3 次告警；不重复扣款 |
| 回调重复 | `payment_notify` 唯一键 | 幂等返回成功；不重复发权益 |
| 退款卡 REFUNDING | 渠道流水/回调 | 主动查单；失败重试；>3 次转人工 |
| 工单 SLA 超时 | `resolve_due_at`、客服在线 | 升级超管；通知客服主管 |
| 租户越权告警 | `operation_log` ACCESS_DENIED | 冻结会话；审计取证；通知 OWNER |
| 迁移唯一键失败 | 重复数据 | 按第 2 节清理；不要跳过唯一键 |

## 7. 发布检查单

- [ ] `09-acceptance-tests.md` P0 全绿。
- [ ] Flyway 迁移在空库/旧库各跑一遍。
- [ ] OpenAPI lint 通过；前端 mock 与契约一致。
- [ ] 备份完成；回滚包就绪。
- [ ] 监控/告警已配置；值班人确认。
- [ ] 演示数据无 ¥0 退款/错误金额。
- [ ] 安全：JWT 密钥非默认、CORS 白名单、上传限制、越权用例通过。
