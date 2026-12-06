-- ============================================================================
-- 20261204 恢复角色 / 权限 / 菜单管理入口
-- 平台侧新增角色、权限、菜单三张管理页；团队侧新增角色权限配置页。
-- 与 database/03-seed.sql 保持一致，可重复执行。
-- ============================================================================

USE teamcollab;

-- ---------------------------------------------------------------- 平台菜单
INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES
('platform:roles',       0, '角色管理', '/platform/roles',       'platform:role:view',       60, 1),
('platform:permissions', 0, '权限管理', '/platform/permissions', 'platform:permission:view', 70, 1),
('platform:menus',       0, '菜单管理', '/platform/menus',       'platform:menu:view',       80, 1)
ON DUPLICATE KEY UPDATE
    menu_name  = VALUES(menu_name),
    route_path = VALUES(route_path),
    perm_code  = VALUES(perm_code),
    sort_no    = VALUES(sort_no),
    visible    = VALUES(visible),
    is_deleted = 0;

-- 超管：全部平台菜单
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN'
  AND r.is_deleted = 0
  AND m.menu_code IN ('platform:roles', 'platform:permissions', 'platform:menus');

-- 客服：RBAC 页面只读可见（管理按钮由 platform:*:manage 权限控制）
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND r.is_deleted = 0
  AND m.menu_code IN ('platform:roles', 'platform:permissions', 'platform:menus');

-- ---------------------------------------------------------------- 团队菜单
INSERT INTO tenant_menu
    (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible)
SELECT t.id, 'team:roles', 0, '角色权限', '/team/roles', 'team:role:view', 65, 1, 1
FROM tenant t
WHERE t.status = 'ACTIVE'
ON DUPLICATE KEY UPDATE
    menu_name       = VALUES(menu_name),
    route_path      = VALUES(route_path),
    perm_code       = VALUES(perm_code),
    sort_no         = VALUES(sort_no),
    visible         = VALUES(visible),
    default_visible = VALUES(default_visible);

-- 团队组长默认看到角色权限入口；成员不授予
INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT tr.tenant_id, tr.id, tm.id, 1
FROM tenant_role tr
JOIN tenant_menu tm ON tm.tenant_id = tr.tenant_id AND tm.menu_code = 'team:roles'
WHERE tr.role_code = 'TENANT_OWNER'
  AND tr.is_deleted = 0;
