-- ============================================================================
-- 菜单路由对齐：后端下发的 route_path 必须命中前端真实路由
--
-- 背景：
--   种子里的租户菜单统一写成 /team/xxx，而前端路由是 /workbench、/projects、
--   /tasks……，点菜单直接 404。同时线 3 已上线的通知/导出/工单页面没有挂到菜单。
--   这里只调整演示租户（tenant_id = 1）的菜单数据，不动权限码与业务数据。
-- ============================================================================

-- 1. 已有菜单改为前端真实路由
UPDATE tenant_menu SET route_path = '/workbench'    WHERE tenant_id = 1 AND menu_code = 'team:workbench';
UPDATE tenant_menu SET route_path = '/projects'     WHERE tenant_id = 1 AND menu_code = 'team:projects';
UPDATE tenant_menu SET route_path = '/team/members' WHERE tenant_id = 1 AND menu_code = 'team:members';
UPDATE tenant_menu SET route_path = '/settings/roles' WHERE tenant_id = 1 AND menu_code = 'team:roles';
UPDATE tenant_menu SET route_path = '/plans'        WHERE tenant_id = 1 AND menu_code = 'team:plans';
UPDATE tenant_menu SET route_path = '/tasks'        WHERE tenant_id = 1 AND menu_code = 'team:tasks';
UPDATE tenant_menu SET route_path = '/billing'      WHERE tenant_id = 1 AND menu_code = 'team:billing';
UPDATE tenant_menu SET route_path = '/audit'        WHERE tenant_id = 1 AND menu_code = 'team:audit';

-- 通知中心已由线 3 实现，改为可见并指向真实页面
UPDATE tenant_menu SET route_path = '/notices', visible = 1 WHERE tenant_id = 1 AND menu_code = 'team:notifications';

-- 2. 暂无前端页面的菜单先隐藏，避免点进去 404
UPDATE tenant_menu SET visible = 0
WHERE tenant_id = 1 AND menu_code IN
      ('team:project-apply', 'team:menus', 'team:templates', 'team:settings', 'team:profile', 'team:help');

-- 3. 补充线 3 已实现但未挂菜单的页面
INSERT INTO tenant_menu (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible) VALUES
(1, 'team:support', 0, '客服工单', '/support', 'team:support:ticket:view', 160, 1, 1),
(1, 'team:exports', 0, '导出中心', '/exports', 'team:audit:view',          170, 1, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = VALUES(visible);

-- 4. 按角色重建菜单授权：只授真实可访问的页面
DELETE rm FROM tenant_role_menu rm
    INNER JOIN tenant_menu m ON m.id = rm.menu_id
WHERE m.tenant_id = 1;

-- 组长：全部可见菜单
INSERT INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT 1, r.id, m.id, 1
FROM tenant_role r
         INNER JOIN tenant_menu m ON m.tenant_id = r.tenant_id AND m.visible = 1
WHERE r.tenant_id = 1 AND r.role_code = 'TENANT_OWNER';

-- 团队管理员：除菜单配置外全部可见
INSERT INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT 1, r.id, m.id, 1
FROM tenant_role r
         INNER JOIN tenant_menu m ON m.tenant_id = r.tenant_id AND m.visible = 1
WHERE r.tenant_id = 1 AND r.role_code = 'TENANT_ADMIN' AND m.menu_code <> 'team:menus';

-- 团队成员：日常工作所需
INSERT INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT 1, r.id, m.id, 1
FROM tenant_role r
         INNER JOIN tenant_menu m ON m.tenant_id = r.tenant_id AND m.visible = 1
WHERE r.tenant_id = 1 AND r.role_code = 'TENANT_MEMBER'
  AND m.menu_code IN ('team:workbench', 'team:projects', 'team:tasks', 'team:plans',
                      'team:members', 'team:notifications', 'team:support');

-- 观察员：只看不写
INSERT INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT 1, r.id, m.id, 1
FROM tenant_role r
         INNER JOIN tenant_menu m ON m.tenant_id = r.tenant_id AND m.visible = 1
WHERE r.tenant_id = 1 AND r.role_code = 'TENANT_VIEWER'
  AND m.menu_code IN ('team:workbench', 'team:projects', 'team:tasks', 'team:plans', 'team:notifications');

-- 5. 平台菜单：补齐前端已实现但未挂的页面，移除没有页面的占位菜单
UPDATE platform_menu SET visible = 0
WHERE menu_code IN ('platform:dashboard', 'platform:tenants', 'platform:onboarding');
INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES ('platform:tickets', 0, '客服工单台', '/platform/tickets', 'platform:ticket:view', 95, 1),
       ('platform:refunds', 0, '退款工作台', '/platform/refunds', 'platform:order:view', 85, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = VALUES(visible);

-- 平台角色重新授权：只保留真实页面
DELETE rm FROM platform_role_menu rm INNER JOIN platform_menu m ON m.id = rm.menu_id;

-- 超级管理员：全部可见页
INSERT INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
         INNER JOIN platform_menu m ON m.visible = 1
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN';

-- 平台客服：服务链路相关页面
INSERT INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
         INNER JOIN platform_menu m ON m.visible = 1
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND m.menu_code IN ('platform:tenants', 'platform:plans', 'platform:orders',
                      'platform:refunds', 'platform:tickets');
