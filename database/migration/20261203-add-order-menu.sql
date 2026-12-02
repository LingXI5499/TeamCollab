-- ============================================================================
-- 20261203 · 加入订单系统入口
-- ----------------------------------------------------------------------------
-- 1) 平台侧新增「订单管理」，超管与客服都可见
-- 2) 团队侧新增「订单」，只给组长，成员不接触账单
-- 3) 只补菜单与角色映射，不恢复退款、发票、对账、催收等旧商业页面
-- 适用于已有库；全新库由 03-seed.sql 直接生成
-- ============================================================================

SET NAMES utf8mb4;
USE teamcollab;

-- ---------------------------------------------------------------------------
-- 1. 平台订单菜单
-- ---------------------------------------------------------------------------
INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES ('platform:orders', 0, '订单管理', '/platform/orders', 'platform:order:view', 30, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1, is_deleted = 0;

INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
JOIN platform_menu m ON m.menu_code = 'platform:orders' AND m.is_deleted = 0
WHERE r.role_code IN ('PLATFORM_SUPER_ADMIN', 'PLATFORM_SUPPORT');

-- 平台订单权限在旧种子里已经存在，这里兜底补齐，避免空库只跑迁移时缺权限
INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status, remark)
VALUES
('platform:order:view',   '订单查看', 'PLATFORM', 'API',    'billing', 1, '订单与支付流水'),
('platform:order:manage', '订单管理', 'PLATFORM', 'BUTTON', 'billing', 1, '关单、补单、重放回调')
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name), status = 1;

INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM platform_role r
JOIN permission p ON p.perm_code IN ('platform:order:view', 'platform:order:manage')
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN';

INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM platform_role r
JOIN permission p ON p.perm_code = 'platform:order:view'
WHERE r.role_code = 'PLATFORM_SUPPORT';

-- ---------------------------------------------------------------------------
-- 2. 团队订单菜单：组长可见，成员不可见
-- ---------------------------------------------------------------------------
INSERT INTO tenant_menu (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible)
SELECT t.id, 'team:billing', 0, '订单', '/billing/orders', 'team:billing:view', 90, 1, 1
FROM tenant t
WHERE t.is_deleted = 0
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1, default_visible = 1;

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.id, m.id, 1
FROM tenant_role r
JOIN tenant_menu m ON m.tenant_id = r.tenant_id AND m.menu_code = 'team:billing'
WHERE r.role_code = 'TENANT_OWNER' AND r.is_deleted = 0;

-- 成员不接触订单与金额；即使历史上误绑过，这里也清掉
DELETE rm FROM tenant_role_menu rm
JOIN tenant_role r ON r.id = rm.role_id
JOIN tenant_menu m ON m.id = rm.menu_id
WHERE r.role_code = 'TENANT_MEMBER' AND m.menu_code = 'team:billing';

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT r.tenant_id, r.id, 'team:billing:view'
FROM tenant_role r
WHERE r.role_code = 'TENANT_OWNER' AND r.is_deleted = 0;
