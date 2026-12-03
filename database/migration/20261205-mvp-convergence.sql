-- ============================================================================
-- 20261205 MVP 收敛：平台 9 菜单 / 租户 9-6 菜单 / 单套餐 TEAM
-- 只做一次幂等的数据收敛，不改表结构、不加字段和索引。
-- 可重复执行；执行后 database/02-verify.sql 的 MVP 校验项应全部通过。
-- ============================================================================

USE teamcollab;

SET @tenant_id := (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001' LIMIT 1);

-- ---------------------------------------------------------------- 平台权限
-- MVP 只启用 19 个平台权限，其余保留记录但停用
UPDATE permission SET status = 0
WHERE scope = 'PLATFORM' AND perm_code NOT IN (
    'platform:tenant:list', 'platform:tenant:detail', 'platform:tenant:create',
    'platform:tenant:update', 'platform:tenant:suspend',
    'platform:order:view', 'platform:order:manage',
    'platform:admin:view', 'platform:admin:manage',
    'platform:ticket:view', 'platform:ticket:assign', 'platform:ticket:close',
    'platform:role:view', 'platform:role:manage',
    'platform:permission:view', 'platform:permission:manage',
    'platform:menu:view', 'platform:menu:manage',
    'platform:audit:view'
);
UPDATE permission SET status = 1
WHERE scope = 'PLATFORM' AND perm_code IN (
    'platform:tenant:list', 'platform:tenant:detail', 'platform:tenant:create',
    'platform:tenant:update', 'platform:tenant:suspend',
    'platform:order:view', 'platform:order:manage',
    'platform:admin:view', 'platform:admin:manage',
    'platform:ticket:view', 'platform:ticket:assign', 'platform:ticket:close',
    'platform:role:view', 'platform:role:manage',
    'platform:permission:view', 'platform:permission:manage',
    'platform:menu:view', 'platform:menu:manage',
    'platform:audit:view'
);

-- 超管：只绑定启用的平台权限
DELETE FROM platform_role_permission
WHERE role_id = (SELECT id FROM platform_role WHERE role_code = 'PLATFORM_SUPER_ADMIN' LIMIT 1);
INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM platform_role r
JOIN permission p ON p.scope = 'PLATFORM' AND p.status = 1
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN';

-- 客服：只保留租户 / 订单 / 工单三组，旧的多余绑定全部清掉
DELETE FROM platform_role_permission
WHERE role_id = (SELECT id FROM platform_role WHERE role_code = 'PLATFORM_SUPPORT' LIMIT 1);
INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM platform_role r
JOIN permission p ON p.scope = 'PLATFORM' AND p.status = 1
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND p.perm_code IN (
      'platform:tenant:list', 'platform:tenant:detail', 'platform:tenant:create',
      'platform:tenant:update', 'platform:tenant:suspend',
      'platform:order:view', 'platform:order:manage',
      'platform:ticket:view', 'platform:ticket:assign', 'platform:ticket:close'
  );

-- ---------------------------------------------------------------- 平台菜单 9 项
INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES
('platform:tenants',        0, '租户管理',   '/platform/tenants',          'platform:tenant:list',     20, 1),
('platform:orders',         0, '订单管理',   '/platform/orders',           'platform:order:view',      30, 1),
('platform:admins',         0, '客服账号',   '/platform/support-accounts', 'platform:admin:view',      40, 1),
('platform:tickets',        0, '客服工单',   '/platform/tickets',          'platform:ticket:view',     50, 1),
('platform:roles',          0, '角色管理',   '/platform/roles',            'platform:role:view',       60, 1),
('platform:permissions',    0, '权限管理',   '/platform/permissions',      'platform:permission:view', 70, 1),
('platform:menus',          0, '菜单管理',   '/platform/menus',            'platform:menu:view',       80, 1),
('platform:operation-logs', 0, '操作日志',   '/platform/operation-logs',   'platform:audit:view',      90, 1),
('platform:audit-logs',     0, '审计日志',   '/platform/audit-logs',       'platform:audit:view',     100, 1)
ON DUPLICATE KEY UPDATE
    menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no),
    visible = VALUES(visible), is_deleted = 0;

-- 历史平台菜单逻辑删除，保证只剩 MVP 9 项
UPDATE platform_menu SET is_deleted = 1
WHERE menu_code NOT IN (
    'platform:tenants', 'platform:orders', 'platform:admins', 'platform:tickets',
    'platform:roles', 'platform:permissions', 'platform:menus',
    'platform:operation-logs', 'platform:audit-logs'
);

-- 超管可见全部 9 项
DELETE FROM platform_role_menu
WHERE role_id = (SELECT id FROM platform_role WHERE role_code = 'PLATFORM_SUPER_ADMIN' LIMIT 1);
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN';

-- 客服只可见租户、订单、工单
DELETE FROM platform_role_menu
WHERE role_id = (SELECT id FROM platform_role WHERE role_code = 'PLATFORM_SUPPORT' LIMIT 1);
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r
JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND m.menu_code IN ('platform:tenants', 'platform:orders', 'platform:tickets');

-- ---------------------------------------------------------------- 单套餐
UPDATE package_plan SET status = 0 WHERE plan_code <> 'TEAM';
UPDATE package_plan
SET plan_name = '全能版', monthly_price = 200.00, year_discount = 1.00,
    seat_limit = 20, seat_price = 0.00, project_limit = -1, audit_days = 30,
    custom_role_limit = -1, storage_gb = 100, api_limit = 0, trial_days = 0,
    feature_json = '{"sso":true,"api":true,"export":true,"allPermissions":true}',
    status = 1
WHERE plan_code = 'TEAM';

-- ---------------------------------------------------------------- 团队菜单 9 项
INSERT INTO tenant_menu
    (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible)
SELECT t.id, v.menu_code, 0, v.menu_name, v.route_path, v.perm_code, v.sort_no, 1, 1
FROM tenant t
JOIN (
    SELECT 'team:workbench' menu_code, '工作台' menu_name, '/workbench' route_path, 'team:workbench:view' perm_code, 10 sort_no
    UNION ALL SELECT 'team:projects', '项目', '/projects', 'team:project:view', 20
    UNION ALL SELECT 'team:tasks', '任务', '/tasks', 'team:task:view', 30
    UNION ALL SELECT 'team:plans', '计划', '/plans', 'team:plan:view', 40
    UNION ALL SELECT 'team:chat', '团队群聊', '/chat', 'team:project:view', 50
    UNION ALL SELECT 'team:members', '成员', '/team/members', 'team:member:view', 60
    UNION ALL SELECT 'team:notifications', '通知', '/notices', 'team:notification:view', 70
    UNION ALL SELECT 'team:support', '客服工单', '/support', 'team:support:ticket:view', 80
    UNION ALL SELECT 'team:billing', '订单', '/billing/orders', 'team:billing:view', 90
) v
WHERE t.is_deleted = 0
ON DUPLICATE KEY UPDATE
    menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no),
    visible = 1, default_visible = 1;

-- 历史租户菜单隐藏，不物理删除
UPDATE tenant_menu SET visible = 0
WHERE menu_code NOT IN (
    'team:workbench', 'team:projects', 'team:tasks', 'team:plans', 'team:chat',
    'team:members', 'team:notifications', 'team:support', 'team:billing'
);

-- ---------------------------------------------------------------- 团队权限
-- BOSS 全量 TENANT 权限
INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT tr.tenant_id, tr.id, p.perm_code
FROM tenant_role tr
JOIN permission p ON p.scope = 'TENANT' AND p.status = 1
WHERE tr.role_code = 'TENANT_OWNER' AND tr.is_deleted = 0;

-- 成员：只保留日常协作 8 项，清掉历史多余绑定
DELETE trp FROM tenant_role_permission trp
JOIN tenant_role tr ON tr.id = trp.role_id
WHERE tr.role_code = 'TENANT_MEMBER' AND tr.is_deleted = 0;

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT tr.tenant_id, tr.id, p.perm_code
FROM tenant_role tr
JOIN permission p ON p.scope = 'TENANT' AND p.status = 1
WHERE tr.role_code = 'TENANT_MEMBER' AND tr.is_deleted = 0
  AND p.perm_code IN (
      'team:workbench:view', 'team:project:view',
      'team:plan:view', 'team:plan:manage', 'team:task:view',
      'team:attachment:upload', 'team:notification:view', 'team:notice:view'
  );

-- 团队角色菜单：BOSS 9 项，成员 6 项
DELETE trm FROM tenant_role_menu trm
JOIN tenant_role tr ON tr.id = trm.role_id
WHERE tr.role_code IN ('TENANT_OWNER', 'TENANT_MEMBER') AND tr.is_deleted = 0;

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT tr.tenant_id, tr.id, tm.id, 1
FROM tenant_role tr
JOIN tenant_menu tm ON tm.tenant_id = tr.tenant_id AND tm.visible = 1
WHERE tr.role_code = 'TENANT_OWNER' AND tr.is_deleted = 0
  AND tm.menu_code IN (
      'team:workbench', 'team:projects', 'team:tasks', 'team:plans', 'team:chat',
      'team:members', 'team:notifications', 'team:support', 'team:billing'
  );

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT tr.tenant_id, tr.id, tm.id, 1
FROM tenant_role tr
JOIN tenant_menu tm ON tm.tenant_id = tr.tenant_id AND tm.visible = 1
WHERE tr.role_code = 'TENANT_MEMBER' AND tr.is_deleted = 0
  AND tm.menu_code IN (
      'team:workbench', 'team:projects', 'team:tasks', 'team:plans',
      'team:chat', 'team:notifications'
  );

-- ---------------------------------------------------------------- 演示租户套餐快照
UPDATE tenant
SET plan_code = 'TEAM', seat_limit = 20, status = 'ACTIVE',
    billing_status = 'ACTIVE', lifecycle_stage = 'ACTIVE'
WHERE tenant_code = 'TENANT-001';

UPDATE tenant_subscription ts
JOIN (
    SELECT tenant_id, MAX(seq) AS max_seq
    FROM tenant_subscription
    WHERE tenant_id = @tenant_id
    GROUP BY tenant_id
) latest ON latest.tenant_id = ts.tenant_id AND latest.max_seq = ts.seq
SET ts.plan_code = 'TEAM', ts.plan_version = 1, ts.seat_limit = 20, ts.project_limit = -1,
    ts.feature_json = '{"sso":true,"api":true,"export":true,"allPermissions":true}',
    ts.status = 'ACTIVE';

-- 演示租户续费日与服务期终点对齐（只在为空或早于今天时补齐，避免覆盖真实支付数据）
UPDATE tenant
SET period_start = COALESCE(period_start, CURDATE()),
    period_end = CASE WHEN period_end IS NULL OR period_end < CURDATE()
                      THEN DATE_ADD(CURDATE(), INTERVAL 30 DAY) ELSE period_end END,
    renew_date = CASE WHEN renew_date IS NULL OR renew_date < CURDATE()
                      THEN CASE WHEN period_end IS NULL OR period_end < CURDATE()
                                THEN DATE_ADD(CURDATE(), INTERVAL 30 DAY) ELSE period_end END
                      ELSE renew_date END
WHERE tenant_code = 'TENANT-001';
