-- ============================================================
-- 平台初始化数据
-- 唯一超级管理员 / 2 类平台角色（超管+客服）/ 平台菜单 / 四档套餐
-- 密码为 BCrypt 占位，部署时必须替换
-- ============================================================

-- 唯一超级管理员
INSERT INTO platform_admin (username, password, real_name, email, status)
VALUES ('admin', '$2a$10$REPLACE_WITH_BCRYPT_HASH', '陆沉', 'admin@teamcollab.local', 1);

-- 2 类平台角色（最小配置，按用户规模；规模上来再拆出运营/财务/审计/运维）
INSERT INTO platform_role (role_code, role_name, is_unique, data_scope, remark)
VALUES ('PLATFORM_SUPER_ADMIN', '超级管理员', 1, 'ALL', '最终 BOSS：管员工+权限/菜单/角色分配+退款终审+兜底，唯一仅转让'),
       ('PLATFORM_SUPPORT', '平台客服', 0, 'TENANT_SERVICE', '租户整条服务链：注册/登录/开通/订单/退款初审/工单/回访，无 RBAC 与终审权');

-- 超管绑定
INSERT INTO platform_admin_role (admin_id, role_id)
SELECT a.id, r.id
FROM platform_admin a, platform_role r
WHERE a.username = 'admin' AND r.role_code = 'PLATFORM_SUPER_ADMIN';

-- 平台客服账号（当前 1 人，按服务量可增配）
INSERT INTO platform_admin (username, password, real_name, email, status)
VALUES ('support', '$2a$10$REPLACE_WITH_BCRYPT_HASH', '顾棠', 'support@teamcollab.local', 1);
INSERT INTO platform_admin_role (admin_id, role_id)
SELECT a.id, r.id
FROM platform_admin a, platform_role r
WHERE a.username = 'support' AND r.role_code = 'PLATFORM_SUPPORT';

-- 四档套餐
INSERT INTO package_plan (plan_code, plan_name, monthly_price, year_discount, seat_limit, project_limit, audit_days, custom_role_limit)
VALUES ('STARTER', 'Starter', 0.00, 1.00, 3, 3, 7, 2),
       ('TEAM', 'Team', 199.00, 0.80, 10, 10, 90, 5),
       ('BUSINESS', 'Business', 499.00, 0.80, 20, 30, 180, 10),
       ('ENTERPRISE', 'Enterprise', 1299.00, 0.80, 50, -1, 365, -1);

-- 平台菜单（与 prototype/admin.html 导航一致）
INSERT INTO platform_menu (parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES (0, '运营看板', '/platform/dashboard', 'platform:dashboard:view', 10, 1),
       (0, '租户管理', '/platform/tenants', 'platform:tenant:list', 20, 1),
       (0, '开通与初始化', '/platform/onboarding', 'platform:onboarding:manage', 30, 1),
       (0, '角色管理', '/platform/roles', 'platform:role:manage', 40, 1),
       (0, '权限管理', '/platform/permissions', 'platform:permission:manage', 50, 1),
       (0, '菜单管理', '/platform/menus', 'platform:menu:manage', 60, 1),
       (0, '平台账号', '/platform/admins', 'platform:admin:manage', 70, 1),
       (0, '套餐与优惠券', '/platform/plans', 'platform:plan:manage', 80, 1),
       (0, '订单与财务', '/platform/orders', 'platform:order:manage', 90, 1),
       (0, '平台审计', '/platform/audit', 'platform:audit:view', 100, 1);

-- 平台权限点（最小集，完整清单按原型补充）
INSERT INTO platform_permission (perm_code, perm_name, perm_type, parent_id)
VALUES ('platform:dashboard:view', '运营看板查看', 'MENU', 0),
       ('platform:tenant:list', '租户列表', 'API', 0),
       ('platform:tenant:create', '开通租户', 'BUTTON', 0),
       ('platform:onboarding:manage', '初始化管理', 'BUTTON', 0),
       ('platform:role:manage', '角色维护', 'BUTTON', 0),
       ('platform:permission:manage', '权限维护', 'BUTTON', 0),
       ('platform:menu:manage', '菜单维护', 'BUTTON', 0),
       ('platform:admin:manage', '平台账号任命', 'BUTTON', 0),
       ('platform:plan:manage', '套餐维护', 'BUTTON', 0),
       ('platform:order:manage', '订单管理', 'BUTTON', 0),
       ('platform:order:refund', '退款审批', 'BUTTON', 0),
       ('platform:audit:view', '审计查看', 'MENU', 0),
       ('platform:audit:export', '审计导出', 'API', 0);
