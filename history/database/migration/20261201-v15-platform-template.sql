-- v15：平台项目模板管理权限与菜单
-- 团队端模板库只读已发布版本；平台超管维护草稿、发布与下架，客服只读

INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status)
VALUES ('platform:template:view', '项目模板查看', 'PLATFORM', 'MENU', 'project', 1)
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name), status = 1;

INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status)
VALUES ('platform:template:manage', '项目模板版本管理', 'PLATFORM', 'BUTTON', 'project', 1)
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name), status = 1;

-- 超管：查看 + 管理；客服：只读
INSERT INTO platform_role_permission (role_id, perm_code)
SELECT r.id, 'platform:template:view'
FROM platform_role r
WHERE r.role_code IN ('PLATFORM_SUPER_ADMIN', 'PLATFORM_SUPPORT')
  AND r.is_deleted = 0
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

INSERT INTO platform_role_permission (role_id, perm_code)
SELECT r.id, 'platform:template:manage'
FROM platform_role r
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN'
  AND r.is_deleted = 0
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES ('platform:templates', 0, '项目模板', '/platform/templates', 'platform:template:view', 35, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
                        perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1;

-- 菜单授权：超管与客服都可进入，客服页面内按 manage 权限隐藏写操作
INSERT INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
         INNER JOIN platform_menu m ON m.menu_code = 'platform:templates' AND m.is_deleted = 0
WHERE r.role_code IN ('PLATFORM_SUPER_ADMIN', 'PLATFORM_SUPPORT')
  AND r.is_deleted = 0
ON DUPLICATE KEY UPDATE visible = 1;
