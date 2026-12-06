-- ============================================================================
-- 观察员补「通知查看」权限
--
-- 背景：
--   20261201-align-menu-routes.sql 给 TENANT_VIEWER 授了通知菜单，
--   但 tenant_role_permission 里漏了 team:notification:view，
--   观察员点「通知」会 403。通知是只读的个人消息，观察员应当能看。
--
-- 执行后如果观察员仍看不到通知，说明 Redis 权限缓存没失效：
--   redis-cli DEL tc:cache:rbac:perm:T:1:11
--   （或 INCR tc:cache:rbac:ver:1 让该租户全部权限缓存过期）
-- 线上改角色权限必须走 RBAC 接口，由接口负责 INCR 版本号。
-- ============================================================================

INSERT INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT 1, r.id, 'team:notification:view'
FROM tenant_role r
WHERE r.tenant_id = 1
  AND r.role_code = 'TENANT_VIEWER'
  AND NOT EXISTS (
      SELECT 1 FROM tenant_role_permission rp
      WHERE rp.tenant_id = 1
        AND rp.role_id = r.id
        AND rp.perm_code = 'team:notification:view'
  );
