-- 修复提前续费导致“当前套餐”显示未来一期的问题。
-- 背景：旧逻辑支付成功后会把上一期直接置 SUPERSEDED，导致 tenant_subscription
-- 只剩未来服务期。当前页按覆盖今天的快照展示，这里把仍覆盖今天的上一期恢复 ACTIVE；
-- 未来一期保持 ACTIVE，到期后由 selectCurrentActive 自动切换。
-- 幂等：只有“今天没有任何 ACTIVE 快照”时才恢复一条。

UPDATE tenant_subscription s
    INNER JOIN (
        SELECT tenant_id, MAX(seq) AS seq
        FROM tenant_subscription
        WHERE status = 'SUPERSEDED'
          AND period_start <= CURDATE()
          AND period_end >= CURDATE()
        GROUP BY tenant_id
    ) latest ON latest.tenant_id = s.tenant_id AND latest.seq = s.seq
SET s.status = 'ACTIVE'
WHERE NOT EXISTS (
    SELECT 1
    FROM (
        SELECT tenant_id
        FROM tenant_subscription
        WHERE status = 'ACTIVE'
          AND period_start <= CURDATE()
          AND period_end >= CURDATE()
    ) current_active
    WHERE current_active.tenant_id = s.tenant_id
);
