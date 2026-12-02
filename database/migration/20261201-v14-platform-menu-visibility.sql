-- v14：修正平台运营页菜单可见性，并补齐客服角色菜单授权
-- 背景：v13 引入的平台看板、租户管理、开通初始化三页菜单误置为 visible=0，
--       导致超管与客服侧栏都看不到入口；客服虽已有页面权限码，但缺少菜单绑定。

-- 1. 三个运营页面菜单恢复可见
UPDATE platform_menu
SET visible = 1,
    update_time = NOW()
WHERE route_path IN ('/platform/dashboard', '/platform/tenants', '/platform/onboarding')
  AND is_deleted = 0;

-- 2. 平台超管绑定全部可见菜单（超管本身走全量兜底，这里保证角色菜单抽屉可核对）
INSERT INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
         INNER JOIN platform_menu m ON m.is_deleted = 0 AND m.visible = 1
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN'
  AND r.is_deleted = 0
ON DUPLICATE KEY UPDATE visible = 1;

-- 3. 平台客服补齐运营看板、租户管理、开通初始化三个菜单
INSERT INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
         INNER JOIN platform_menu m ON m.is_deleted = 0 AND m.visible = 1
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND r.is_deleted = 0
  AND m.route_path IN ('/platform/dashboard', '/platform/tenants', '/platform/onboarding')
ON DUPLICATE KEY UPDATE visible = 1;
