-- 14-verify-quota.sql
-- 席位/项目配额与账单一致性校验
USE teamtask;
SET NAMES utf8mb4;

SELECT '租户与成员数' AS check_item, t.code, t.name, t.seat_limit,
       (SELECT COUNT(*) FROM tenant_user u WHERE u.tenant_id = t.id) AS member_count
FROM tenant t
ORDER BY t.id;

SELECT '租户与项目数' AS check_item, t.code, t.name, t.project_limit,
       (SELECT COUNT(*) FROM project p WHERE p.tenant_id = t.id) AS project_count
FROM tenant t
ORDER BY t.id;

SELECT '成员超席位' AS check_item, COUNT(*) AS bad_rows
FROM tenant t
WHERE (SELECT COUNT(*) FROM tenant_user u WHERE u.tenant_id = t.id) > t.seat_limit;

SELECT '项目超配额' AS check_item, COUNT(*) AS bad_rows
FROM tenant t
WHERE (SELECT COUNT(*) FROM project p WHERE p.tenant_id = t.id) > t.project_limit;

SELECT '订单金额与支付金额不一致' AS check_item, COUNT(*) AS bad_rows
FROM tenant_order o
         LEFT JOIN (SELECT order_id, SUM(amount) AS paid_amount
                    FROM payment_record
                    WHERE status = 'SUCCESS'
                    GROUP BY order_id) p ON p.order_id = o.id
WHERE o.status IN ('PAID', 'ACTIVE')
  AND (p.paid_amount IS NULL OR p.paid_amount <> o.amount);

SELECT '有效订阅与租户状态不一致' AS check_item, COUNT(*) AS bad_rows
FROM tenant t
WHERE t.status = 'ACTIVE'
  AND NOT EXISTS (SELECT 1 FROM tenant_subscription s WHERE s.tenant_id = t.id AND s.status = 'ACTIVE');

SELECT '配额校验结论' AS check_item,
       CASE WHEN (
           SELECT COUNT(*) FROM tenant t
           WHERE (SELECT COUNT(*) FROM tenant_user u WHERE u.tenant_id = t.id) > t.seat_limit
              OR (SELECT COUNT(*) FROM project p WHERE p.tenant_id = t.id) > t.project_limit
       ) = 0 THEN 'PASS' ELSE 'FAIL' END AS result;
