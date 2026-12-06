-- 13-verify-state-machine.sql
-- 任务/订单/订阅状态校验
USE teamtask;
SET NAMES utf8mb4;

SELECT '任务状态分布' AS check_item, status, COUNT(*) AS cnt
FROM task
GROUP BY status
ORDER BY FIELD(status, 'NOT_STARTED', 'IN_PROGRESS', 'OVERDUE', 'DONE', 'ARCHIVED');

SELECT '非法任务状态' AS check_item, COUNT(*) AS bad_rows
FROM task
WHERE status NOT IN ('NOT_STARTED', 'IN_PROGRESS', 'OVERDUE', 'DONE', 'ARCHIVED');

SELECT '已完成但无完成时间' AS check_item, COUNT(*) AS bad_rows
FROM task
WHERE status = 'DONE' AND completed_at IS NULL;

SELECT '已归档但无归档时间' AS check_item, COUNT(*) AS bad_rows
FROM task
WHERE status = 'ARCHIVED' AND archived_at IS NULL;

SELECT '订单状态分布' AS check_item, status, COUNT(*) AS cnt
FROM tenant_order
GROUP BY status;

SELECT '非法订单状态' AS check_item, COUNT(*) AS bad_rows
FROM tenant_order
WHERE status NOT IN ('CREATED', 'PAID', 'ACTIVE', 'REFUNDING', 'REFUNDED', 'CLOSED');

SELECT '订阅状态分布' AS check_item, status, COUNT(*) AS cnt
FROM tenant_subscription
GROUP BY status;

SELECT '状态机校验结论' AS check_item,
       CASE WHEN (
           SELECT COUNT(*) FROM task
           WHERE status NOT IN ('NOT_STARTED', 'IN_PROGRESS', 'OVERDUE', 'DONE', 'ARCHIVED')
              OR (status = 'DONE' AND completed_at IS NULL)
              OR (status = 'ARCHIVED' AND archived_at IS NULL)
       ) = 0 THEN 'PASS' ELSE 'FAIL' END AS result;
