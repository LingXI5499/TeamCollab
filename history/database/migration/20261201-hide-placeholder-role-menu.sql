-- ============================================================================
-- 下线「角色与权限」占位入口
--
-- 背景：
--   团队域 RBAC 目前只有登录态读取接口（/api/users/me/permissions、/menus），
--   还没有租户角色/权限的查询与分配接口；前端 /settings/roles 仍是 PlaceholderPage。
--   菜单继续挂着会让演示用户点进一个空壳页，因此先隐藏入口，
--   等线 1 补齐团队 RBAC 接口和页面后再恢复 visible = 1 并重新授权。
-- ============================================================================

UPDATE tenant_menu
SET visible = 0
WHERE tenant_id = 1
  AND menu_code = 'team:roles';

DELETE rm FROM tenant_role_menu rm
    INNER JOIN tenant_menu m ON m.id = rm.menu_id
WHERE m.tenant_id = 1
  AND m.menu_code = 'team:roles';
