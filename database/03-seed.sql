-- ============================================================================
-- TeamCollab · 种子数据
-- ----------------------------------------------------------------------------
-- 前提   已执行 01-schema.sql
-- 执行   mysql -u root -p teamcollab < database/03-seed.sql
-- 特性   幂等：主数据 ON DUPLICATE KEY UPDATE，关联表 INSERT IGNORE，可重复执行
-- 内容   权限目录 77 条（平台 35 / 租户 24 / 项目 18）
--        平台 2 角色 2 账号、4 档套餐、10 项平台菜单
--        星舟科技 1 租户 12 成员 9 项目，含阶段/任务/计划/订单/退款/工单/审计
-- 密码   所有账号演示口令统一 TeamCollab@2026；生产部署前必须替换为真实用户密码
-- ============================================================================

SET NAMES utf8mb4;
USE teamcollab;

-- ============================================================================
-- 1. 权限目录（三域 77 条，唯一真相源）
-- ============================================================================
INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status, remark) VALUES
-- 平台域 35 条：客服 28 + 超管独有 7
('platform:dashboard:view',        '运营看板查看',       'PLATFORM', 'MENU',   'dashboard', 1, '平台首页 KPI 与趋势'),
('platform:tenant:list',           '租户列表',           'PLATFORM', 'API',    'tenant',    1, '分页查询全部租户'),
('platform:tenant:detail',         '租户详情',           'PLATFORM', 'API',    'tenant',    1, '租户元数据，不含业务正文'),
('platform:tenant:create',         '开通租户',           'PLATFORM', 'BUTTON', 'tenant',    1, '三步开通向导'),
('platform:tenant:update',         '编辑租户',           'PLATFORM', 'BUTTON', 'tenant',    1, '改名称、行业、套餐内容'),
('platform:tenant:suspend',        '停用/恢复租户',      'PLATFORM', 'BUTTON', 'tenant',    1, '软停用，保留 30 天'),
('platform:tenant:manage',         '租户注销与交付',     'PLATFORM', 'BUTTON', 'tenant',    1, '审批注销、推进数据打包与交付'),
('platform:onboarding:view',       '初始化查看',         'PLATFORM', 'MENU',   'tenant',    1, '开通进度与激活状态'),
('platform:onboarding:manage',     '初始化管理',         'PLATFORM', 'BUTTON', 'tenant',    1, '重发激活、代填企业信息'),
('platform:order:view',            '订单查看',           'PLATFORM', 'API',    'billing',   1, '订单与支付流水'),
('platform:order:manage',          '订单管理',           'PLATFORM', 'BUTTON', 'billing',   1, '关单、补单、重放回调'),
('platform:order:refund:review',   '退款初审',           'PLATFORM', 'BUTTON', 'billing',   1, '客服核事实：订单有效性与凭证'),
('platform:order:refund:track',    '退款跟踪',           'PLATFORM', 'BUTTON', 'billing',   1, '催办渠道、查看退款进度'),
('platform:finance:revenue:view',  '收入指标查看',       'PLATFORM', 'API',    'billing',   1, 'MRR/ARR，不含成本净利'),
('platform:finance:invoice:view',  '发票查看',           'PLATFORM', 'API',    'billing',   1, '发票与红冲记录'),
('platform:finance:invoice:issue', '发票开具',           'PLATFORM', 'BUTTON', 'billing',   1, '协助租户开票'),
('platform:plan:view',             '套餐查看',           'PLATFORM', 'API',    'billing',   1, '套餐与权益配额'),
('platform:plan:manage',           '套餐内容维护',       'PLATFORM', 'BUTTON', 'billing',   1, '改权益，不含改价'),
('platform:ticket:view',           '工单查看',           'PLATFORM', 'MENU',   'support',   1, '客服工单台'),
('platform:ticket:assign',         '工单指派',           'PLATFORM', 'BUTTON', 'support',   1, '指派与转交'),
('platform:ticket:close',          '工单关闭',           'PLATFORM', 'BUTTON', 'support',   1, '解决后关闭'),
('platform:audit:view',            '平台审计查看',       'PLATFORM', 'MENU',   'audit',     1, '操作与登录日志，只读'),
('platform:message:send',          '公告与消息触达',     'PLATFORM', 'BUTTON', 'support',   1, '站内信/邮件公告'),
('platform:support:grant:request', '申请业务只读授权',   'PLATFORM', 'BUTTON', 'support',   1, '向租户组长申请，≤24h'),
('platform:support:grant:view',    '查看授权状态',       'PLATFORM', 'API',    'support',   1, '授权范围与到期时间'),
('platform:role:view',             '平台角色查看',       'PLATFORM', 'API',    'rbac',      1, '只读，客服可看不可改'),
('platform:permission:view',       '平台权限查看',       'PLATFORM', 'API',    'rbac',      1, '只读'),
('platform:menu:view',             '平台菜单查看',       'PLATFORM', 'API',    'rbac',      1, '只读'),
('platform:admin:view',            '平台账号查看',       'PLATFORM', 'API',    'rbac',      1, '只读'),
('platform:role:manage',           '平台角色维护',       'PLATFORM', 'BUTTON', 'rbac',      1, '超管独有：增删改角色'),
('platform:permission:manage',     '平台权限维护',       'PLATFORM', 'BUTTON', 'rbac',      1, '超管独有：维护权限目录'),
('platform:menu:manage',           '平台菜单维护',       'PLATFORM', 'BUTTON', 'rbac',      1, '超管独有：发布菜单'),
('platform:admin:manage',          '平台账号任命',       'PLATFORM', 'BUTTON', 'rbac',      1, '超管独有：任命/停用客服'),
('platform:finance:profit:view',   '盈利查看',           'PLATFORM', 'API',    'billing',   1, '超管独有：成本/毛利/净利'),
('platform:order:refund:approve',  '退款终审',           'PLATFORM', 'BUTTON', 'billing',   1, '超管独有：定金额并发起退款'),

-- 租户域 24 条
('team:workbench:view',     '团队工作台',       'TENANT', 'MENU',   'team',    1, '团队首页'),
('team:member:view',        '成员查看',         'TENANT', 'API',    'team',    1, '成员列表与详情'),
('team:member:invite',      '邀请成员',         'TENANT', 'BUTTON', 'team',    1, '发邀请、占席位'),
('team:member:remove',      '移除成员',         'TENANT', 'BUTTON', 'team',    1, '释放席位'),
('team:member:role:assign', '分配团队角色',     'TENANT', 'BUTTON', 'rbac',    1, '改成员内置身份'),
('team:project:view',       '项目查看',         'TENANT', 'API',    'project', 1, '本租户全部项目'),
('team:project:create',     '直接创建项目',     'TENANT', 'BUTTON', 'project', 1, '仅 OWNER/ADMIN'),
('team:project:archive',    '归档项目',         'TENANT', 'BUTTON', 'project', 1, '归档后可恢复'),
('team:project:apply',      '申请创建项目',     'TENANT', 'BUTTON', 'project', 1, 'MEMBER 走审批'),
('team:project:apply:approve', '审批项目申请',  'TENANT', 'BUTTON', 'project', 1, 'OWNER/ADMIN 审批'),
('team:role:view',          '团队角色查看',     'TENANT', 'API',    'rbac',    1, '角色与权限只读'),
('team:role:manage',        '团队角色维护',     'TENANT', 'BUTTON', 'rbac',    1, '改角色权限，受套餐上限'),
('team:menu:manage',        '团队菜单配置',     'TENANT', 'BUTTON', 'rbac',    1, '仅 OWNER'),
('team:audit:view',         '团队审计查看',     'TENANT', 'MENU',   'audit',   1, '本租户操作日志'),
('team:audit:export',       '团队审计导出',     'TENANT', 'API',    'audit',   1, '导出需二次确认'),
('team:billing:view',       '账单查看',         'TENANT', 'API',    'billing', 1, '订单、发票、用量'),
('team:billing:pay',        '支付与续费',       'TENANT', 'BUTTON', 'billing', 1, '仅 OWNER'),
('team:settings:edit',      '团队设置编辑',     'TENANT', 'BUTTON', 'team',    1, '名称、Logo、时区'),
('team:settings:transfer',  '转让/解散团队',    'TENANT', 'BUTTON', 'team',    1, '仅 OWNER'),
('team:plan:view',          '计划总览',         'TENANT', 'MENU',   'plan',    1, '周/日计划看板'),
('team:plan:manage',        '计划管理',         'TENANT', 'BUTTON', 'plan',    1, '审阅与退回计划'),
('team:task:view',          '任务总览',         'TENANT', 'API',    'task',    1, '跨项目任务列表'),
('team:attachment:upload',  '附件上传',         'TENANT', 'BUTTON', 'task',    1, '受存储配额限制'),
('team:notification:view',  '通知查看',         'TENANT', 'API',    'team',    1, '站内通知'),
('team:support:ticket:create', '提交工单',       'TENANT', 'BUTTON', 'support', 1, '向平台客服提问或报障'),
('team:support:ticket:view',   '查看工单',       'TENANT', 'API',    'support', 1, '仅本租户工单与回复'),
('team:notice:view',           '公告查看',       'TENANT', 'API',    'team',    1, '平台公告与版本更新'),

-- 项目域 18 条
('project:view',            '项目查看',         'PROJECT', 'API',    'project', 1, '项目概览与看板'),
('project:edit',            '项目编辑',         'PROJECT', 'BUTTON', 'project', 1, '改名称、目标、起止'),
('project:phase:manage',    '阶段管理',         'PROJECT', 'BUTTON', 'project', 1, '拆阶段、设负责人'),
('project:phase:accept',    '阶段验收',         'PROJECT', 'BUTTON', 'project', 1, '验收阶段交付'),
('project:member:view',     '项目成员查看',     'PROJECT', 'API',    'project', 1, '成员与角色'),
('project:member:invite',   '邀请进项目',       'PROJECT', 'BUTTON', 'project', 1, '从租户成员中选择'),
('project:member:remove',   '移出项目',         'PROJECT', 'BUTTON', 'project', 1, '保留历史任务'),
('project:role:view',       '项目角色查看',     'PROJECT', 'API',    'rbac',    1, '角色与权限只读'),
('project:role:manage',     '项目角色维护',     'PROJECT', 'BUTTON', 'rbac',    1, '受模板开放范围约束'),
('project:menu:manage',     '项目菜单配置',     'PROJECT', 'BUTTON', 'rbac',    1, '项目内导航裁剪'),
('project:task:view',       '任务查看',         'PROJECT', 'API',    'task',    1, '项目内全部任务'),
('project:task:create',     '创建任务',         'PROJECT', 'BUTTON', 'task',    1, '创建时必须写完成条件'),
('project:task:assign',     '指派任务',         'PROJECT', 'BUTTON', 'task',    1, '改负责人'),
('project:task:submit',     '提交任务',         'PROJECT', 'BUTTON', 'task',    1, '提交待验收'),
('project:task:verify',     '验收任务',         'PROJECT', 'BUTTON', 'task',    1, '不可验收本人提交'),
('project:task:comment',    '任务评论',         'PROJECT', 'BUTTON', 'task',    1, '评论与 @'),
('project:plan:view',       '计划查看',         'PROJECT', 'API',    'plan',    1, '项目周/日计划'),
('project:plan:manage',     '计划提交',         'PROJECT', 'BUTTON', 'plan',    1, '写与提交周/日计划')
ON DUPLICATE KEY UPDATE
    perm_name = VALUES(perm_name), scope = VALUES(scope), perm_type = VALUES(perm_type),
    perm_group = VALUES(perm_group), status = VALUES(status), remark = VALUES(remark);

-- ============================================================================
-- 2. 平台角色、账号、菜单
-- ============================================================================
INSERT INTO platform_role (role_code, role_name, is_unique, data_scope, status, remark) VALUES
('PLATFORM_SUPER_ADMIN', '超级管理员', 1, 'ALL',            1, '最终 BOSS：管员工 + 分配权限/菜单/角色 + 退款终审 + 兜底；唯一，仅可转让'),
('PLATFORM_SUPPORT',     '平台客服',   0, 'TENANT_SERVICE', 1, '租户整条服务链：注册/登录协助、开通、订单、退款初审、工单、回访')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), is_unique = VALUES(is_unique),
    data_scope = VALUES(data_scope), status = VALUES(status), remark = VALUES(remark);

INSERT INTO platform_admin (username, password, real_name, email, status) VALUES
('admin',   '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '陆沉', 'admin@teamcollab.local',   1),
('support', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '顾棠', 'support@teamcollab.local', 1)
ON DUPLICATE KEY UPDATE real_name = VALUES(real_name), email = VALUES(email), status = VALUES(status);

INSERT IGNORE INTO platform_admin_role (admin_id, role_id, role_code)
SELECT a.id, r.id, r.role_code FROM platform_admin a, platform_role r
WHERE a.username = 'admin' AND r.role_code = 'PLATFORM_SUPER_ADMIN';

INSERT IGNORE INTO platform_admin_role (admin_id, role_id, role_code)
SELECT a.id, r.id, r.role_code FROM platform_admin a, platform_role r
WHERE a.username = 'support' AND r.role_code = 'PLATFORM_SUPPORT';

-- 超管：PLATFORM 全量 35 条（并集）
INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code FROM platform_role r, permission p
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN' AND p.scope = 'PLATFORM';

-- 客服：28 条（只读查看 + 租户服务链，不含 7 条超管独有：RBAC 四项 + 盈利 + 退款终审 + 套餐维护）
INSERT IGNORE INTO platform_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code FROM platform_role r, permission p
WHERE r.role_code = 'PLATFORM_SUPPORT' AND p.scope = 'PLATFORM'
  AND p.perm_code NOT IN (
      'platform:role:manage', 'platform:permission:manage', 'platform:menu:manage',
      'platform:admin:manage', 'platform:finance:profit:view', 'platform:order:refund:approve',
      'platform:plan:manage'
  );

INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible) VALUES
('platform:dashboard',  0, '运营看板',     '/platform/dashboard',  'platform:dashboard:view',  10, 1),
('platform:tenants',    0, '租户管理',     '/platform/tenants',    'platform:tenant:list',     20, 1),
('platform:offboarding',0, '租户注销',     '/platform/offboarding','platform:tenant:manage',   25, 1),
('platform:onboarding', 0, '开通与初始化', '/platform/onboarding', 'platform:onboarding:view', 30, 1),
('platform:roles',      0, '角色管理',     '/platform/roles',      'platform:role:view',       40, 1),
('platform:permissions',0, '权限管理',     '/platform/permissions','platform:permission:view', 50, 1),
('platform:menus',      0, '菜单管理',     '/platform/menus',      'platform:menu:view',       60, 1),
('platform:admins',     0, '平台账号',     '/platform/admins',     'platform:admin:view',      70, 1),
('platform:plans',      0, '套餐与优惠券', '/platform/plans',      'platform:plan:view',       80, 1),
('platform:orders',     0, '订单与财务',   '/platform/orders',     'platform:order:view',      90, 1),
('platform:audit',      0, '平台审计',     '/platform/audit',      'platform:audit:view',     100, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = VALUES(visible);

-- 超管可见 11 项
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1 FROM platform_role r, platform_menu m
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN' AND m.is_deleted = 0;

-- 客服可见 6 项：不做 RBAC 分配，菜单里隐藏角色/权限/菜单/账号
INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1 FROM platform_role r, platform_menu m
WHERE r.role_code = 'PLATFORM_SUPPORT' AND m.is_deleted = 0
  AND m.menu_code IN ('platform:dashboard','platform:tenants','platform:onboarding',
                      'platform:plans','platform:orders','platform:audit');

-- ============================================================================
-- 3. 套餐
-- ============================================================================
INSERT INTO package_plan (plan_code, plan_name, monthly_price, year_discount, seat_limit, seat_price,
                          project_limit, audit_days, custom_role_limit, storage_gb, api_limit, trial_days,
                          feature_json, plan_version, status) VALUES
('STARTER',    'Starter',    0.00,    1.00,  3,  0.00,   3,   7,  2,   1,   10000, 14,
 '{"sso":false,"api":false,"export":false}', 1, 1),
('TEAM',       'Team',       199.00,  0.80, 10, 20.00,  10,  90,  5,  10,   100000, 14,
 '{"sso":false,"api":true,"export":true}', 1, 1),
('BUSINESS',   'Business',   499.00,  0.80, 20, 20.00,  30, 180, 10,  50,   500000, 14,
 '{"sso":true,"api":true,"export":true}', 1, 1),
('ENTERPRISE', 'Enterprise', 1299.00, 0.80, 50, 30.00,  -1, 365, -1, 200,        0, 30,
 '{"sso":true,"api":true,"export":true,"dedicated":true}', 1, 1)
ON DUPLICATE KEY UPDATE
    plan_name = VALUES(plan_name), monthly_price = VALUES(monthly_price),
    year_discount = VALUES(year_discount), seat_limit = VALUES(seat_limit),
    seat_price = VALUES(seat_price), project_limit = VALUES(project_limit),
    audit_days = VALUES(audit_days), custom_role_limit = VALUES(custom_role_limit),
    storage_gb = VALUES(storage_gb), api_limit = VALUES(api_limit),
    trial_days = VALUES(trial_days), feature_json = VALUES(feature_json), status = VALUES(status);

-- ============================================================================
-- 4. 演示租户：星舟科技（BUSINESS 套餐，20 席）
-- ============================================================================
INSERT INTO tenant (tenant_code, tenant_name, industry, company_size, plan_code, seat_limit, seat_used,
                    owner_name, owner_email, status, billing_status, lifecycle_stage,
                    trial_end, renew_date, period_start, period_end,
                    activated_at, initialized_at, first_project_at) VALUES
('TENANT-001', '星舟科技', '互联网/软件', '11-20', 'BUSINESS', 20, 12,
 '林知远', 'lin.zhiyuan@xingzhou.com', 'ACTIVE', 'ACTIVE', 'ACTIVE',
 NULL, '2026-12-20', '2026-08-12', '2026-12-20',
 '2026-08-12 09:20:00', '2026-08-12 11:40:00', '2026-08-13 10:05:00')
ON DUPLICATE KEY UPDATE
    tenant_name = VALUES(tenant_name), industry = VALUES(industry), company_size = VALUES(company_size),
    plan_code = VALUES(plan_code), seat_limit = VALUES(seat_limit), seat_used = VALUES(seat_used),
    owner_name = VALUES(owner_name), owner_email = VALUES(owner_email), status = VALUES(status),
    billing_status = VALUES(billing_status), lifecycle_stage = VALUES(lifecycle_stage),
    renew_date = VALUES(renew_date), period_start = VALUES(period_start), period_end = VALUES(period_end);

SET @tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001');

INSERT INTO tenant_subscription (tenant_id, seq, prev_id, plan_code, plan_version, seat_limit,
                                 project_limit, feature_json, period_start, period_end, status, source_order_no) VALUES
(@tenant_id, 1, NULL, 'BUSINESS', 1, 20, 30, '{"sso":true,"api":true,"export":true,"storage_gb":50}',
 '2026-08-12', '2026-12-20', 'ACTIVE', 'ORD-20261126-015')
ON DUPLICATE KEY UPDATE plan_code = VALUES(plan_code), seat_limit = VALUES(seat_limit),
    project_limit = VALUES(project_limit), feature_json = VALUES(feature_json),
    period_start = VALUES(period_start), period_end = VALUES(period_end), status = VALUES(status);

INSERT INTO tenant_usage_snapshot (tenant_id, stat_month, seat_used, project_count, storage_mb, api_calls) VALUES
(@tenant_id, '2026-11', 12, 9, 1834, 26480)
ON DUPLICATE KEY UPDATE seat_used = VALUES(seat_used), project_count = VALUES(project_count),
    storage_mb = VALUES(storage_mb), api_calls = VALUES(api_calls);

-- ============================================================================
-- 5. 团队成员：12 位真实人物（与 prototype/members.html 一致）
-- ============================================================================
INSERT INTO sys_user (email, phone, password_hash, real_name, status, last_login_at) VALUES
('lin.zhiyuan@xingzhou.com',  '13800001001', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '林知远', 1, '2026-12-01 09:12:00'),
('zhou.yuan@xingzhou.com',    '13800001002', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '周予安', 1, '2026-12-01 09:05:00'),
('su.wan@xingzhou.com',       '13800001003', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '苏晚',   1, '2026-12-01 08:58:00'),
('chen.fang@xingzhou.com',    '13800001004', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '陈放',   1, '2026-12-01 09:20:00'),
('gu.xiaoman@xingzhou.com',   '13800001005', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '顾小满', 1, '2026-11-30 18:40:00'),
('xu.che@xingzhou.com',       '13800001006', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '许澈',   1, '2026-12-01 09:30:00'),
('chen.yinuo@xingzhou.com',   '13800001007', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '陈一诺', 1, '2026-12-01 08:45:00'),
('zhao.ming@xingzhou.com',    '13800001008', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '赵明',   1, '2026-12-01 09:02:00'),
('li.ke@xingzhou.com',        '13800001009', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '李可',   1, '2026-12-01 09:18:00'),
('tang.tang@xingzhou.com',    '13800001010', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '唐棠',   1, '2026-11-30 17:50:00'),
('gu.yan@xingzhou.com',       '13800001011', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '顾言',   1, '2026-11-30 16:10:00'),
('jiang.ning@xingzhou.com',   '13800001012', '$2a$10$SPSuRuyhDDgjIZVToauWNe./Fks7Mgm5otjE7q6JG2Fy7kQp54P.K', '江宁',   1, NULL)
ON DUPLICATE KEY UPDATE real_name = VALUES(real_name), phone = VALUES(phone), status = VALUES(status);

INSERT INTO tenant_member (tenant_id, user_id, user_name, email, phone, dept, team_role, seat_status, joined_at, last_active)
SELECT @tenant_id, u.id, u.real_name, u.email, u.phone, v.dept, v.team_role, v.seat_status,
       v.joined_at, v.last_active
FROM sys_user u
JOIN (
    SELECT 'lin.zhiyuan@xingzhou.com' AS email, '产品 · 项目负责人' AS dept, 'OWNER'  AS team_role, 'ACTIVE'  AS seat_status, '2026-08-12 09:20:00' AS joined_at, '2026-12-01 09:12:00' AS last_active
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',    '前端 · 技术负责人', 'ADMIN',  'ACTIVE',  '2026-08-20 10:00:00', '2026-12-01 09:05:00'
    UNION ALL SELECT 'su.wan@xingzhou.com',       '产品 · 官网方向',   'ADMIN',  'ACTIVE',  '2026-08-22 10:00:00', '2026-12-01 08:58:00'
    UNION ALL SELECT 'chen.fang@xingzhou.com',    '后端 · 交付负责人', 'MEMBER', 'ACTIVE',  '2026-09-01 10:00:00', '2026-12-01 09:20:00'
    UNION ALL SELECT 'gu.xiaoman@xingzhou.com',   '法务 · 合规方向',   'MEMBER', 'ACTIVE',  '2026-09-08 10:00:00', '2026-11-30 18:40:00'
    UNION ALL SELECT 'xu.che@xingzhou.com',       '数据 · 增长方向',   'MEMBER', 'ACTIVE',  '2026-09-12 10:00:00', '2026-12-01 09:30:00'
    UNION ALL SELECT 'chen.yinuo@xingzhou.com',   '后端 · 订单域',     'MEMBER', 'ACTIVE',  '2026-09-15 10:00:00', '2026-12-01 08:45:00'
    UNION ALL SELECT 'zhao.ming@xingzhou.com',    '后端 · 搜索域',     'MEMBER', 'ACTIVE',  '2026-09-18 10:00:00', '2026-12-01 09:02:00'
    UNION ALL SELECT 'li.ke@xingzhou.com',        '测试 · 质量',       'MEMBER', 'ACTIVE',  '2026-09-20 10:00:00', '2026-12-01 09:18:00'
    UNION ALL SELECT 'tang.tang@xingzhou.com',    '前端 · 品牌视觉',   'MEMBER', 'ACTIVE',  '2026-09-26 10:00:00', '2026-11-30 17:50:00'
    UNION ALL SELECT 'gu.yan@xingzhou.com',       '数据顾问（外部）',  'VIEWER', 'ACTIVE',  '2026-10-08 10:00:00', '2026-11-30 16:10:00'
    UNION ALL SELECT 'jiang.ning@xingzhou.com',   '外部协作（只读）',  'VIEWER', 'INVITED', '2026-11-28 15:00:00', NULL
) v ON v.email = u.email
ON DUPLICATE KEY UPDATE user_name = VALUES(user_name), dept = VALUES(dept),
    team_role = VALUES(team_role), seat_status = VALUES(seat_status), last_active = VALUES(last_active);

-- 团队角色：内置 4 个
INSERT INTO tenant_role (tenant_id, role_code, role_name, role_type, data_scope, is_system, status, remark) VALUES
(@tenant_id, 'TENANT_OWNER',  '组长 / 所有者', 'BUILTIN', 'TENANT', 1, 1, '唯一 OWNER：全团队 + 全部项目，可转让/解散，验收不可自验'),
(@tenant_id, 'TENANT_ADMIN',  '团队管理员',   'BUILTIN', 'TENANT', 1, 1, '管成员、角色、项目与审计；不能支付、不能转让团队'),
(@tenant_id, 'TENANT_MEMBER', '团队成员',     'BUILTIN', 'SELF',   1, 1, '在被授权项目内执行任务；建项目需申请'),
(@tenant_id, 'TENANT_VIEWER', '观察员',       'BUILTIN', 'SELF',   1, 1, '只读被授权项目的看板、任务与计划')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), data_scope = VALUES(data_scope),
    status = VALUES(status), remark = VALUES(remark);

SET @role_owner  = (SELECT id FROM tenant_role WHERE tenant_id = @tenant_id AND role_code = 'TENANT_OWNER');
SET @role_admin  = (SELECT id FROM tenant_role WHERE tenant_id = @tenant_id AND role_code = 'TENANT_ADMIN');
SET @role_member = (SELECT id FROM tenant_role WHERE tenant_id = @tenant_id AND role_code = 'TENANT_MEMBER');
SET @role_viewer = (SELECT id FROM tenant_role WHERE tenant_id = @tenant_id AND role_code = 'TENANT_VIEWER');

-- 成员绑定团队角色：内置身份与角色一一对应
INSERT IGNORE INTO tenant_member_role (tenant_id, member_id, role_id)
SELECT m.tenant_id, m.id,
       CASE m.team_role WHEN 'OWNER' THEN @role_owner WHEN 'ADMIN' THEN @role_admin
                        WHEN 'MEMBER' THEN @role_member ELSE @role_viewer END
FROM tenant_member m
WHERE m.tenant_id = @tenant_id AND m.is_deleted = 0;

-- 团队菜单：route_path 必须与前端路由一致（前端 /workbench、/projects、/tasks…）
INSERT INTO tenant_menu (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible) VALUES
(@tenant_id, 'team:workbench',     0, '工作台',     '/workbench',           'team:workbench:view',      10, 1, 1),
(@tenant_id, 'team:projects',      0, '项目',       '/projects',            'team:project:view',        20, 1, 1),
(@tenant_id, 'team:project-apply', 0, '项目申请',   '/team/project-apply',  'team:project:apply',       30, 0, 0),
(@tenant_id, 'team:members',       0, '成员',       '/team/members',        'team:member:view',         40, 1, 1),
(@tenant_id, 'team:roles',         0, '角色权限',   '/settings/roles',      'team:role:view',           50, 1, 1),
(@tenant_id, 'team:menus',         0, '菜单配置',   '/team/menus',          'team:menu:manage',         60, 0, 0),
(@tenant_id, 'team:plans',         0, '计划总览',   '/plans',               'team:plan:view',           70, 1, 1),
(@tenant_id, 'team:tasks',         0, '任务',       '/tasks',               'team:task:view',           80, 1, 1),
(@tenant_id, 'team:templates',     0, '项目模板',   '/team/templates',      'team:project:view',        90, 0, 0),
(@tenant_id, 'team:billing',       0, '账单与套餐', '/billing',             'team:billing:view',       100, 1, 1),
(@tenant_id, 'team:audit',         0, '审计日志',   '/audit',               'team:audit:view',         110, 1, 1),
(@tenant_id, 'team:settings',      0, '团队设置',   '/team/settings',       'team:settings:edit',      120, 0, 0),
(@tenant_id, 'team:notifications', 0, '通知中心',   '/notices',             'team:notification:view',  130, 1, 1),
(@tenant_id, 'team:profile',       0, '个人资料',   '/team/profile',        NULL,                      140, 0, 0),
(@tenant_id, 'team:help',          0, '帮助中心',   '/team/help',           NULL,                      150, 0, 0),
(@tenant_id, 'team:support',       0, '客服工单',   '/support',             'team:support:ticket:view', 160, 1, 1),
(@tenant_id, 'team:exports',       0, '导出中心',   '/exports',             'team:audit:view',         170, 1, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = VALUES(visible),
    default_visible = VALUES(default_visible);

-- 团队角色权限：OWNER 24 / ADMIN 21 / MEMBER 10 / VIEWER 3
INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT @tenant_id, @role_owner, p.perm_code FROM permission p WHERE p.scope = 'TENANT';

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT @tenant_id, @role_admin, p.perm_code FROM permission p
WHERE p.scope = 'TENANT' AND p.perm_code NOT IN
      ('team:settings:transfer', 'team:billing:pay', 'team:menu:manage');

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT @tenant_id, @role_member, p.perm_code FROM permission p
WHERE p.scope = 'TENANT' AND p.perm_code IN
      ('team:workbench:view','team:member:view','team:project:view','team:project:apply',
       'team:role:view','team:plan:view','team:plan:manage','team:task:view',
       'team:attachment:upload','team:notification:view',
       'team:support:ticket:create','team:support:ticket:view');

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT @tenant_id, @role_viewer, p.perm_code FROM permission p
WHERE p.scope = 'TENANT' AND p.perm_code IN
      ('team:workbench:view','team:project:view','team:plan:view');

-- 团队角色菜单：只授前端真实存在的页面
INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT @tenant_id, @role_owner, m.id, 1 FROM tenant_menu m
WHERE m.tenant_id = @tenant_id AND m.visible = 1;

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT @tenant_id, @role_admin, m.id, 1 FROM tenant_menu m
WHERE m.tenant_id = @tenant_id AND m.visible = 1 AND m.menu_code <> 'team:menus';

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT @tenant_id, @role_member, m.id, 1 FROM tenant_menu m
WHERE m.tenant_id = @tenant_id AND m.visible = 1 AND m.menu_code IN
      ('team:workbench','team:projects','team:tasks','team:plans',
       'team:members','team:notifications','team:support');

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT @tenant_id, @role_viewer, m.id, 1 FROM tenant_menu m
WHERE m.tenant_id = @tenant_id AND m.visible = 1 AND m.menu_code IN
      ('team:workbench','team:projects','team:tasks','team:plans','team:notifications');

-- 江宁的待接受邀请
INSERT INTO tenant_invite (tenant_id, user_id, email, user_name, team_role, invite_code, inviter_id,
                           source, status, expire_time) VALUES
(@tenant_id, (SELECT id FROM sys_user WHERE email = 'jiang.ning@xingzhou.com'),
 'jiang.ning@xingzhou.com', '江宁', 'VIEWER', 'INV-XZ-20261128-001',
 (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'),
 'TEAM', 'PENDING', '2026-12-05 15:00:00')
ON DUPLICATE KEY UPDATE status = VALUES(status), expire_time = VALUES(expire_time);

-- ============================================================================
-- 6. 项目模板与角色模板
-- ============================================================================
INSERT INTO project_template (tmpl_code, tmpl_name, version, status, content_json, publish_status,
                              plan_scope, content_hash, changelog, source_version, default_role_template_code) VALUES
('SOFTWARE',    '软件项目',   2, 1, '{"phases":["需求与原型","开发实现","测试验收","上线与复盘"]}',
 'PUBLISHED', '["TEAM","BUSINESS","ENTERPRISE"]', 'a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90', '增加验收阶段，2026-10 发布', 1, 'PROJECT_LEAD'),
('ENGINEERING', '工程项目',   1, 1, '{"phases":["勘察设计","施工准备","现场施工","竣工验收"]}',
 'PUBLISHED', '["BUSINESS","ENTERPRISE"]', NULL, '首版', 0, 'PROJECT_LEAD'),
('LEGAL',       '法律项目',   1, 1, '{"phases":["立项与范围","材料审查","意见出具","归档"]}',
 'PUBLISHED', '["TEAM","BUSINESS","ENTERPRISE"]', NULL, '首版', 0, 'PROJECT_LEAD'),
('ECONOMIC',    '经济项目',   1, 1, '{"phases":["选题与假设","数据采集","分析建模","结论输出"]}',
 'PUBLISHED', '["TEAM","BUSINESS","ENTERPRISE"]', NULL, '首版', 0, 'PROJECT_LEAD'),
('THESIS',      '期末设计',   1, 1, '{"phases":["开题","资料与实验","撰写","答辩"]}',
 'PUBLISHED', '["STARTER","TEAM"]', NULL, '首版', 0, 'PROJECT_LEAD'),
('CUSTOM',      '自定义',     1, 1, '{"phases":[]}',
 'PUBLISHED', '["TEAM","BUSINESS","ENTERPRISE"]', NULL, '空模板，由团队自建阶段', 0, 'PROJECT_LEAD')
ON DUPLICATE KEY UPDATE tmpl_name = VALUES(tmpl_name), status = VALUES(status),
    content_json = VALUES(content_json), publish_status = VALUES(publish_status),
    plan_scope = VALUES(plan_scope), changelog = VALUES(changelog);

INSERT IGNORE INTO project_template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
JOIN (
    SELECT 'PROJECT_LEAD'   AS code, '项目负责人' AS name, '拆阶段、派任务、验收阶段交付' AS remark
    UNION ALL SELECT 'PROJECT_MEMBER', '项目成员',   '领任务、写计划、提交完成条件'
    UNION ALL SELECT 'PROJECT_VIEWER', '项目观察员', '只读看板、任务与计划'
) r
WHERE t.tmpl_code IN ('SOFTWARE','ENGINEERING','LEGAL','ECONOMIC','THESIS','CUSTOM');

-- 角色治理模板：三个已发布版本，权限码与 permission(PROJECT) 对齐
INSERT INTO role_template (role_code, role_name, version, scope, permissions_json, menus_json,
                           data_scope, publish_status, description, published_at) VALUES
('PROJECT_LEAD', '项目负责人', 1, 'PROJECT',
 '["project:view","project:edit","project:phase:manage","project:phase:accept","project:member:view","project:member:invite","project:role:view","project:task:view","project:task:create","project:task:assign","project:task:verify","project:plan:view"]',
 '["project:overview","project:phases","project:tasks","project:plans","project:members","project:roles"]',
 'PROJECT', 'PUBLISHED', '拆阶段、派任务、验收；不可验收本人提交的任务', '2026-10-01 10:00:00'),
('PROJECT_MEMBER', '项目成员', 1, 'PROJECT',
 '["project:view","project:member:view","project:role:view","project:task:view","project:task:create","project:task:submit","project:task:comment","project:plan:view","project:plan:manage"]',
 '["project:overview","project:tasks","project:plans","project:members"]',
 'SELF', 'PUBLISHED', '执行任务、提交完成条件、写计划；无验收权', '2026-10-01 10:00:00'),
('PROJECT_VIEWER', '项目观察员', 1, 'PROJECT',
 '["project:view","project:task:view","project:plan:view"]',
 '["project:overview","project:tasks","project:plans"]',
 'SELF', 'PUBLISHED', '只读看板、任务与计划；不能提交、不能评论', '2026-10-01 10:00:00')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), permissions_json = VALUES(permissions_json),
    menus_json = VALUES(menus_json), data_scope = VALUES(data_scope),
    publish_status = VALUES(publish_status), description = VALUES(description);

INSERT INTO tenant_role_template (tenant_id, role_code, role_name, version, source_role_template_id,
                                  permissions_json, menus_json, data_scope, status) VALUES
(@tenant_id, 'QA_LEAD', '测试负责人', 1,
 (SELECT id FROM role_template WHERE role_code = 'PROJECT_LEAD' AND version = 1),
 '["project:view","project:member:view","project:role:view","project:task:view","project:task:create","project:task:assign","project:task:verify","project:plan:view"]',
 '["project:overview","project:phases","project:tasks","project:plans","project:members"]',
 'PROJECT', 'ACTIVE')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), permissions_json = VALUES(permissions_json),
    menus_json = VALUES(menus_json), status = VALUES(status);

-- ============================================================================
-- 7. 九个项目（与 prototype/members.html 的项目矩阵一致）
-- ============================================================================
INSERT INTO project (tenant_id, project_code, project_name, goal, description, template_id, template_version,
                     industry, owner_member_id, start_date, end_date, status, customized) VALUES
(@tenant_id, 'PRJ-2026-001', '校园二手交易平台',
 '让校园闲置物品在 3 天内完成撮合，覆盖发布、搜索、下单、站内信全链路',
 '团队主力项目，6 人参与，当前处于测试验收阶段', (SELECT id FROM project_template WHERE tmpl_code='SOFTWARE' AND version=2),
 2, '互联网/软件', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 '2026-09-01', '2026-12-15', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-002', '星图 App',
 '把 PC 端的项目看板搬到移动端，支持离线查看与推送提醒',
 '5 人参与，接口网关与登录页改版并行', (SELECT id FROM project_template WHERE tmpl_code='SOFTWARE' AND version=2),
 2, '互联网/软件', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.fang@xingzhou.com'),
 '2026-09-20', '2026-12-30', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-003', '数据中台',
 '统一订单、用户、埋点三类数据源，输出可复用的指标层',
 '4 人参与，重点在口径统一与同步稳定性', (SELECT id FROM project_template WHERE tmpl_code='SOFTWARE' AND version=2),
 2, '数据', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 '2026-10-08', '2027-01-20', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-004', '官网改版',
 '把官网从品牌展示升级为可转化的获客入口，首屏转化率提升 30%',
 '内容、设计、开发三段推进', (SELECT id FROM project_template WHERE tmpl_code='SOFTWARE' AND version=2),
 2, '品牌', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 '2026-10-15', '2026-12-10', 'ACTIVE', 1),
(@tenant_id, 'PRJ-2026-005', '增长实验',
 '用 4 组 A/B 实验验证注册转化路径，形成可复用的增长手册',
 '经济模板，指标口径已自定义', (SELECT id FROM project_template WHERE tmpl_code='ECONOMIC' AND version=1),
 1, '增长', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='xu.che@xingzhou.com'),
 '2026-10-20', '2026-12-28', 'ACTIVE', 1),
(@tenant_id, 'PRJ-2026-006', '合规审查',
 '完成供应商合同与隐私政策的合规审查，输出风险清单与整改建议',
 '法务主导，研发配合', (SELECT id FROM project_template WHERE tmpl_code='LEGAL' AND version=1),
 1, '法务', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 '2026-11-01', '2026-12-20', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-007', '2027 届毕业设计 · 知识图谱',
 '构建古籍实体关系图谱，完成 5000 条三元组标注与检索验证',
 '论文模板，2 人协作', (SELECT id FROM project_template WHERE tmpl_code='THESIS' AND version=1),
 1, '教育', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 '2026-11-05', '2027-05-30', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-008', '市政道路巡检系统',
 '把道路病害上报到派单处置压缩到 24 小时内，覆盖 6 个城区',
 '工程模板，现场与后台并行', (SELECT id FROM project_template WHERE tmpl_code='ENGINEERING' AND version=1),
 1, '政务', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.yinuo@xingzhou.com'),
 '2026-11-10', '2027-03-31', 'ACTIVE', 0),
(@tenant_id, 'PRJ-2026-009', '供应商合同审查',
 '完成 12 份供应商合同的条款审查，标注违约与付款风险',
 '法务模板，3 人参与', (SELECT id FROM project_template WHERE tmpl_code='LEGAL' AND version=1),
 1, '法务', (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhao.ming@xingzhou.com'),
 '2026-11-15', '2026-12-25', 'ACTIVE', 0)
ON DUPLICATE KEY UPDATE project_name = VALUES(project_name), goal = VALUES(goal),
    description = VALUES(description), owner_member_id = VALUES(owner_member_id),
    start_date = VALUES(start_date), end_date = VALUES(end_date), status = VALUES(status);

SET @p_campus   = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-001');
SET @p_star     = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-002');
SET @p_data     = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-003');
SET @p_web      = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-004');
SET @p_growth   = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-005');
SET @p_legal    = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-006');
SET @p_thesis   = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-007');
SET @p_road     = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-008');
SET @p_contract = (SELECT id FROM project WHERE tenant_id = @tenant_id AND project_code = 'PRJ-2026-009');

-- ============================================================================
-- 7.1 项目申请单：MEMBER 发起、OWNER/ADMIN 审批；通过后回填 project_id
-- 放在项目之后，因为已通过的申请要指回真实项目；申请人必须 ≠ 审批人
-- ============================================================================
INSERT INTO project_apply (tenant_id, apply_no, project_name, goal, template_id, member_count,
                           applicant_id, approver_id, status, reject_reason, project_id,
                           apply_time, approve_time)
SELECT @tenant_id, v.apply_no, v.project_name, v.goal,
       (SELECT id FROM project_template WHERE tmpl_code = 'SOFTWARE' AND version = 1),
       v.member_count,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = v.applicant_email),
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = v.approver_email),
       v.status, v.reject_reason, v.project_id, v.apply_time, v.approve_time
FROM (
    SELECT 'PA-2026-001' AS apply_no, '官网二期：案例中心与线索转化' AS project_name,
           '把官网从展示型升级为线索型：案例库、白皮书下载、表单留资进 CRM' AS goal,
           3 AS member_count, 'chen.fang@xingzhou.com' AS applicant_email,
           'lin.zhiyuan@xingzhou.com' AS approver_email, 'APPROVED' AS status,
           NULL AS reject_reason, @p_web AS project_id,
           '2026-10-09 10:12:00' AS apply_time, '2026-10-09 14:30:00' AS approve_time
    UNION ALL
    SELECT 'PA-2026-002', '客户成功运营台', '把续费预警、健康度评分、回访记录收敛到一个工作台',
           2, 'zhao.ming@xingzhou.com', NULL, 'PENDING', NULL, NULL,
           '2026-11-29 16:40:00', NULL
) v
ON DUPLICATE KEY UPDATE project_name = VALUES(project_name), goal = VALUES(goal),
    member_count = VALUES(member_count), status = VALUES(status), project_id = VALUES(project_id),
    approver_id = VALUES(approver_id), approve_time = VALUES(approve_time);

-- 申请单预招募成员（替代原 member_ids 逗号串），可校验成员真实存在
INSERT IGNORE INTO project_apply_member (tenant_id, apply_id, member_id, suggest_role_code)
SELECT @tenant_id, a.id, m.id, v.suggest_role
FROM project_apply a
JOIN (
    SELECT 'PA-2026-001' AS apply_no, 'chen.fang@xingzhou.com' AS email, 'PROJECT_LEAD'   AS suggest_role
    UNION ALL SELECT 'PA-2026-001', 'tang.tang@xingzhou.com',  'PROJECT_MEMBER'
    UNION ALL SELECT 'PA-2026-001', 'li.ke@xingzhou.com',      'PROJECT_MEMBER'
    UNION ALL SELECT 'PA-2026-002', 'zhao.ming@xingzhou.com',  'PROJECT_LEAD'
    UNION ALL SELECT 'PA-2026-002', 'chen.yinuo@xingzhou.com', 'PROJECT_MEMBER'
) v ON v.apply_no = a.apply_no
JOIN tenant_member m ON m.tenant_id = @tenant_id AND m.email = v.email
WHERE a.tenant_id = @tenant_id;

-- 项目成员：按 members.html 的项目矩阵（江宁待接受邀请，暂不入项目）
INSERT IGNORE INTO project_member (tenant_id, project_id, member_id, join_status, joined_at)
SELECT @tenant_id, v.project_id, m.id, 'ACTIVE', v.joined_at
FROM tenant_member m
JOIN (
    SELECT 'lin.zhiyuan@xingzhou.com' AS email, @p_campus AS project_id, '2026-09-01 10:00:00' AS joined_at
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_thesis,   '2026-11-05 10:00:00'
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_star,     '2026-09-20 10:00:00'
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_data,     '2026-10-08 10:00:00'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_data,     '2026-10-08 10:00:00'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_campus,   '2026-09-01 10:00:00'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_web,      '2026-10-15 10:00:00'
    UNION ALL SELECT 'su.wan@xingzhou.com',      @p_web,      '2026-10-15 10:00:00'
    UNION ALL SELECT 'su.wan@xingzhou.com',      @p_growth,   '2026-10-20 10:00:00'
    UNION ALL SELECT 'chen.fang@xingzhou.com',   @p_star,     '2026-09-20 10:00:00'
    UNION ALL SELECT 'chen.fang@xingzhou.com',   @p_data,     '2026-10-08 10:00:00'
    UNION ALL SELECT 'gu.xiaoman@xingzhou.com',  @p_web,      '2026-10-15 10:00:00'
    UNION ALL SELECT 'gu.xiaoman@xingzhou.com',  @p_legal,    '2026-11-01 10:00:00'
    UNION ALL SELECT 'xu.che@xingzhou.com',      @p_growth,   '2026-10-20 10:00:00'
    UNION ALL SELECT 'xu.che@xingzhou.com',      @p_star,     '2026-09-20 10:00:00'
    UNION ALL SELECT 'chen.yinuo@xingzhou.com',  @p_campus,   '2026-09-01 10:00:00'
    UNION ALL SELECT 'chen.yinuo@xingzhou.com',  @p_road,     '2026-11-10 10:00:00'
    UNION ALL SELECT 'zhao.ming@xingzhou.com',   @p_campus,   '2026-09-01 10:00:00'
    UNION ALL SELECT 'zhao.ming@xingzhou.com',   @p_contract, '2026-11-15 10:00:00'
    UNION ALL SELECT 'li.ke@xingzhou.com',       @p_campus,   '2026-09-01 10:00:00'
    UNION ALL SELECT 'li.ke@xingzhou.com',       @p_thesis,   '2026-11-05 10:00:00'
    UNION ALL SELECT 'tang.tang@xingzhou.com',   @p_star,     '2026-09-20 10:00:00'
    UNION ALL SELECT 'tang.tang@xingzhou.com',   @p_web,      '2026-10-15 10:00:00'
    UNION ALL SELECT 'gu.yan@xingzhou.com',      @p_road,     '2026-11-10 10:00:00'
    UNION ALL SELECT 'gu.yan@xingzhou.com',      @p_campus,   '2026-11-12 10:00:00'
) v ON v.email = m.email
WHERE m.tenant_id = @tenant_id;

-- 项目角色：每个项目 3 个内置角色（从 SOFTWARE 模板复制，项目内可裁剪）
INSERT IGNORE INTO project_role (tenant_id, project_id, role_code, role_name, role_type, data_scope,
                                 source_role_code, template_version, is_customized, status, remark)
SELECT @tenant_id, p.id, r.role_code, r.role_name, 'BUILTIN',
       CASE r.role_code WHEN 'PROJECT_VIEWER' THEN 'SELF' ELSE 'PROJECT' END,
       r.role_code, p.template_version, p.customized, 1, r.remark
FROM project p
JOIN (
    SELECT 'PROJECT_LEAD' AS role_code, '项目负责人' AS role_name, '拆阶段、派任务、验收；不可验收本人提交' AS remark
    UNION ALL SELECT 'PROJECT_MEMBER', '项目成员',   '执行任务、提交完成条件、写周/日计划'
    UNION ALL SELECT 'PROJECT_VIEWER', '项目观察员', '只读看板、任务与计划'
) r
WHERE p.tenant_id = @tenant_id AND p.is_deleted = 0;

-- 项目角色权限：LEAD 12 / MEMBER 9 / VIEWER 3
INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code
FROM project_role r JOIN permission p ON p.scope = 'PROJECT'
WHERE r.role_code = 'PROJECT_LEAD' AND p.perm_code IN
      ('project:view','project:edit','project:phase:manage','project:phase:accept',
       'project:member:view','project:member:invite','project:role:view',
       'project:task:view','project:task:create','project:task:assign','project:task:verify',
       'project:plan:view');

INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code
FROM project_role r JOIN permission p ON p.scope = 'PROJECT'
WHERE r.role_code = 'PROJECT_MEMBER' AND p.perm_code IN
      ('project:view','project:member:view','project:role:view','project:task:view',
       'project:task:create','project:task:submit','project:task:comment',
       'project:plan:view','project:plan:manage');

INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code
FROM project_role r JOIN permission p ON p.scope = 'PROJECT'
WHERE r.role_code = 'PROJECT_VIEWER' AND p.perm_code IN
      ('project:view','project:task:view','project:plan:view');

-- 项目菜单：每个项目 8 项
INSERT IGNORE INTO project_menu (tenant_id, project_id, menu_code, parent_id, menu_name, route_path,
                                 perm_code, sort_no, visible)
SELECT @tenant_id, p.id, m.menu_code, 0, m.menu_name,
       CONCAT('/project/', p.id, m.route_suffix), m.perm_code, m.sort_no, m.visible
FROM project p
JOIN (
    SELECT 'project:overview' AS menu_code, '概览'     AS menu_name, '/overview'  AS route_suffix, 'project:view'         AS perm_code, 10 AS sort_no, 1 AS visible
    UNION ALL SELECT 'project:phases',  '阶段',   '/phases',  'project:phase:manage', 20, 1
    UNION ALL SELECT 'project:tasks',   '任务',   '/tasks',   'project:task:view',    30, 1
    UNION ALL SELECT 'project:plans',   '计划',   '/plans',   'project:plan:view',    40, 1
    UNION ALL SELECT 'project:members', '成员',   '/members', 'project:member:view',  50, 1
    UNION ALL SELECT 'project:roles',   '角色',   '/roles',   'project:role:view',    60, 1
    UNION ALL SELECT 'project:menus',   '菜单',   '/menus',   'project:menu:manage',  70, 0
    UNION ALL SELECT 'project:audit',   '动态',   '/audit',   'project:view',         80, 1
) m
WHERE p.tenant_id = @tenant_id AND p.is_deleted = 0;

-- 项目角色菜单：LEAD 全 8 / MEMBER 4 / VIEWER 3
INSERT IGNORE INTO project_role_menu (tenant_id, project_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.project_id, r.id, m.id, 1
FROM project_role r JOIN project_menu m ON m.project_id = r.project_id
WHERE r.role_code = 'PROJECT_LEAD';

INSERT IGNORE INTO project_role_menu (tenant_id, project_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.project_id, r.id, m.id, 1
FROM project_role r JOIN project_menu m ON m.project_id = r.project_id
WHERE r.role_code = 'PROJECT_MEMBER'
  AND m.menu_code IN ('project:overview','project:tasks','project:plans','project:members');

INSERT IGNORE INTO project_role_menu (tenant_id, project_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.project_id, r.id, m.id, 1
FROM project_role r JOIN project_menu m ON m.project_id = r.project_id
WHERE r.role_code = 'PROJECT_VIEWER'
  AND m.menu_code IN ('project:overview','project:tasks','project:plans');

-- 成员项目角色：一人多项目多角色，权限不跨项目叠加
INSERT IGNORE INTO project_member_role (tenant_id, project_id, member_id, role_id)
SELECT pm.tenant_id, pm.project_id, pm.member_id, r.id
FROM project_member pm
JOIN tenant_member tm ON tm.id = pm.member_id
JOIN project_role r ON r.project_id = pm.project_id
JOIN (
    SELECT 'lin.zhiyuan@xingzhou.com' AS email, @p_campus AS project_id, 'PROJECT_LEAD' AS role_code
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_thesis,   'PROJECT_LEAD'
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_star,     'PROJECT_MEMBER'
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', @p_data,     'PROJECT_MEMBER'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_data,     'PROJECT_LEAD'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_campus,   'PROJECT_MEMBER'
    UNION ALL SELECT 'zhou.yuan@xingzhou.com',   @p_web,      'PROJECT_MEMBER'
    UNION ALL SELECT 'su.wan@xingzhou.com',      @p_web,      'PROJECT_LEAD'
    UNION ALL SELECT 'su.wan@xingzhou.com',      @p_growth,   'PROJECT_MEMBER'
    UNION ALL SELECT 'chen.fang@xingzhou.com',   @p_star,     'PROJECT_LEAD'
    UNION ALL SELECT 'chen.fang@xingzhou.com',   @p_data,     'PROJECT_MEMBER'
    UNION ALL SELECT 'gu.xiaoman@xingzhou.com',  @p_web,      'PROJECT_LEAD'
    UNION ALL SELECT 'gu.xiaoman@xingzhou.com',  @p_legal,    'PROJECT_MEMBER'
    UNION ALL SELECT 'xu.che@xingzhou.com',      @p_growth,   'PROJECT_LEAD'
    UNION ALL SELECT 'xu.che@xingzhou.com',      @p_star,     'PROJECT_MEMBER'
    UNION ALL SELECT 'chen.yinuo@xingzhou.com',  @p_campus,   'PROJECT_MEMBER'
    UNION ALL SELECT 'chen.yinuo@xingzhou.com',  @p_road,     'PROJECT_LEAD'
    UNION ALL SELECT 'zhao.ming@xingzhou.com',   @p_campus,   'PROJECT_MEMBER'
    UNION ALL SELECT 'zhao.ming@xingzhou.com',   @p_contract, 'PROJECT_LEAD'
    UNION ALL SELECT 'li.ke@xingzhou.com',       @p_campus,   'PROJECT_MEMBER'
    UNION ALL SELECT 'li.ke@xingzhou.com',       @p_thesis,   'PROJECT_MEMBER'
    UNION ALL SELECT 'tang.tang@xingzhou.com',   @p_star,     'PROJECT_MEMBER'
    UNION ALL SELECT 'tang.tang@xingzhou.com',   @p_web,      'PROJECT_MEMBER'
    UNION ALL SELECT 'gu.yan@xingzhou.com',      @p_road,     'PROJECT_VIEWER'
    UNION ALL SELECT 'gu.yan@xingzhou.com',      @p_campus,   'PROJECT_VIEWER'
) v ON v.email = tm.email AND v.project_id = pm.project_id AND v.role_code = r.role_code
WHERE pm.tenant_id = @tenant_id;

-- ============================================================================
-- 8. 阶段与阶段负责人
-- ============================================================================
INSERT IGNORE INTO project_phase (tenant_id, project_id, phase_name, sort_no, start_date, end_date,
                                  status, owner_member_id, accept_status)
SELECT @tenant_id, v.project_id, v.phase_name, v.sort_no, v.start_date, v.end_date, v.status,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = v.owner_email),
       v.accept_status
FROM (
    SELECT @p_campus AS project_id, '需求与原型' AS phase_name, 10 AS sort_no, '2026-09-01' AS start_date, '2026-09-30' AS end_date, 'DONE' AS status, 'lin.zhiyuan@xingzhou.com' AS owner_email, 'DONE' AS accept_status
    UNION ALL SELECT @p_campus, '开发实现', 20, '2026-10-01', '2026-11-20', 'DONE',       'zhou.yuan@xingzhou.com',   'DONE'
    UNION ALL SELECT @p_campus, '测试验收', 30, '2026-11-21', '2026-12-05', 'DOING',      'li.ke@xingzhou.com',       'SUBMITTED'
    UNION ALL SELECT @p_campus, '上线与复盘', 40, '2026-12-06', '2026-12-15', 'PENDING',   'lin.zhiyuan@xingzhou.com', 'NONE'
    UNION ALL SELECT @p_star,   '设计',     10, '2026-09-20', '2026-10-20', 'DONE',       'chen.fang@xingzhou.com',   'DONE'
    UNION ALL SELECT @p_star,   '开发',     20, '2026-10-21', '2026-12-10', 'DOING',      'chen.fang@xingzhou.com',   'NONE'
    UNION ALL SELECT @p_star,   '验收',     30, '2026-12-11', '2026-12-30', 'PENDING',    'lin.zhiyuan@xingzhou.com', 'NONE'
    UNION ALL SELECT @p_data,   '调研与口径', 10, '2026-10-08', '2026-10-31', 'DONE',     'zhou.yuan@xingzhou.com',   'DONE'
    UNION ALL SELECT @p_data,   '开发与同步', 20, '2026-11-01', '2026-12-15', 'DOING',    'zhou.yuan@xingzhou.com',   'NONE'
    UNION ALL SELECT @p_data,   '指标验证', 30, '2026-12-16', '2027-01-20', 'PENDING',    'lin.zhiyuan@xingzhou.com', 'NONE'
    UNION ALL SELECT @p_web,    '内容',     10, '2026-10-15', '2026-11-05', 'DONE',       'su.wan@xingzhou.com',      'DONE'
    UNION ALL SELECT @p_web,    '设计',     20, '2026-11-06', '2026-11-25', 'DOING',      'su.wan@xingzhou.com',      'NONE'
    UNION ALL SELECT @p_web,    '开发上线', 30, '2026-11-26', '2026-12-10', 'PENDING',    'su.wan@xingzhou.com',      'NONE'
    UNION ALL SELECT @p_growth, '实验设计', 10, '2026-10-20', '2026-11-15', 'DOING',      'xu.che@xingzhou.com',      'NONE'
    UNION ALL SELECT @p_growth, '实验执行', 20, '2026-11-16', '2026-12-15', 'PENDING',    'xu.che@xingzhou.com',      'NONE'
    UNION ALL SELECT @p_legal,  '材料收集', 10, '2026-11-01', '2026-11-20', 'DOING',      'gu.xiaoman@xingzhou.com',  'NONE'
    UNION ALL SELECT @p_legal,  '审查出意见', 20, '2026-11-21', '2026-12-20', 'PENDING',  'gu.xiaoman@xingzhou.com',  'NONE'
    UNION ALL SELECT @p_thesis, '开题',     10, '2026-11-05', '2026-11-30', 'DONE',       'lin.zhiyuan@xingzhou.com', 'DONE'
    UNION ALL SELECT @p_thesis, '资料与实验', 20, '2026-12-01', '2027-03-31', 'DOING',    'lin.zhiyuan@xingzhou.com', 'NONE'
    UNION ALL SELECT @p_road,   '勘察设计', 10, '2026-11-10', '2026-12-10', 'DOING',      'chen.yinuo@xingzhou.com',  'NONE'
    UNION ALL SELECT @p_road,   '现场试点', 20, '2026-12-11', '2027-02-28', 'PENDING',    'chen.yinuo@xingzhou.com',  'NONE'
    UNION ALL SELECT @p_contract, '条款初审', 10, '2026-11-15', '2026-12-05', 'DOING',    'zhao.ming@xingzhou.com',   'NONE'
    UNION ALL SELECT @p_contract, '风险汇总', 20, '2026-12-06', '2026-12-25', 'PENDING',  'zhao.ming@xingzhou.com',   'NONE'
) v;

SET @ph_campus_test = (SELECT id FROM project_phase WHERE project_id = @p_campus AND phase_name = '测试验收');

-- ============================================================================
-- 9. 任务：覆盖 TODO/DOING/SUBMITTED/DONE/BLOCKED，全部满足"验收人≠负责人"
-- ============================================================================
INSERT INTO task (tenant_id, project_id, task_no, phase_id, task_title, task_desc, assignee_id, creator_id,
                  verifier_id, priority, status, due_date, submitted_at, verified_at,
                  estimate_hours, actual_hours, blocked_reason, completed_at, labels) VALUES
(@tenant_id, @p_campus, 'TSK-2026-001', @ph_campus_test, '项目模板与阶段生成',
 '按软件模板 v2 生成 4 个阶段，校验阶段负责人与权限继承', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 'HIGH', 'DONE', '2026-11-29', '2026-11-28 16:20:00', '2026-11-29 10:05:00', 8.0, 7.5, NULL, '2026-11-29 10:05:00', '模板,阶段'),
(@tenant_id, @p_campus, 'TSK-2026-002', @ph_campus_test, '整理「需求与原型」阶段验收材料',
 '汇总需求文档、原型链接与评审记录，形成阶段验收包', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 'HIGH', 'SUBMITTED', '2026-12-01', '2026-12-01 11:30:00', NULL, 6.0, 6.5, NULL, NULL, '验收,材料'),
(@tenant_id, @p_campus, 'TSK-2026-003', @ph_campus_test, '首页信息流改版',
 '按新信息架构重做首页 feed，首屏加载 ≤1.5s', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'HIGH', 'DOING', '2026-12-02', NULL, NULL, 12.0, 9.0, NULL, NULL, '前端,性能'),
(@tenant_id, @p_campus, 'TSK-2026-004', @ph_campus_test, '个人主页资料编辑',
 '支持头像、昵称、简介编辑与校验', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'NORMAL', 'DOING', '2026-12-04', NULL, NULL, 6.0, 2.5, NULL, NULL, '前端'),
(@tenant_id, @p_campus, 'TSK-2026-005', @ph_campus_test, '商品详情页联调',
 '打通商品、库存、评价三个接口，处理空态与错误码', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.yinuo@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'NORMAL', 'SUBMITTED', '2026-12-01', '2026-11-30 20:10:00', NULL, 8.0, 8.0, NULL, NULL, '联调,接口'),
(@tenant_id, @p_campus, 'TSK-2026-006', @ph_campus_test, '搜索筛选接口',
 '支持价格、成色、校区三维筛选，P95 ≤200ms', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhao.ming@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'HIGH', 'DOING', '2026-11-30', NULL, NULL, 10.0, 8.0, NULL, NULL, '搜索,性能'),
(@tenant_id, @p_campus, 'TSK-2026-007', @ph_campus_test, '下单主链路回归',
 '覆盖下单、支付、取消、退款四条路径，输出回归报告', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='li.ke@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'URGENT', 'SUBMITTED', '2026-12-01', '2026-12-01 10:40:00', NULL, 9.0, 9.5, NULL, NULL, '测试,回归'),
(@tenant_id, @p_campus, 'TSK-2026-008', @ph_campus_test, '订单状态机设计',
 '定义 8 个状态与 14 条迁移，禁止跨状态跳转', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.yinuo@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'NORMAL', 'TODO', '2026-12-05', NULL, NULL, 6.0, NULL, NULL, NULL, '设计,订单'),
(@tenant_id, @p_campus, 'TSK-2026-009', @ph_campus_test, '站内信未读计数',
 '未读数走 Redis 计数，列表与详情一致性校验', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhao.ming@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'LOW', 'BLOCKED', '2026-12-04', NULL, NULL, 4.0, 1.0, '依赖消息中心未读接口，接口方排期 12-06', NULL, '阻塞,消息'),
(@tenant_id, @p_star, 'TSK-2026-010', NULL, '星图 App 接口网关搭建',
 '统一鉴权、限流、灰度路由，接入 3 个后端服务', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.fang@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'HIGH', 'DOING', '2026-12-04', NULL, NULL, 16.0, 9.5, NULL, NULL, '网关,后端'),
(@tenant_id, @p_star, 'TSK-2026-011', NULL, '登录页改版',
 '按品牌规范重做登录页，支持手机号与邮箱双通道', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='tang.tang@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.fang@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'NORMAL', 'SUBMITTED', '2026-12-02', '2026-12-01 09:15:00', NULL, 5.0, 5.0, NULL, NULL, '前端,视觉'),
(@tenant_id, @p_data, 'TSK-2026-012', NULL, '数据同步脚本',
 '订单、用户、埋点三源增量同步，失败自动重试', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.fang@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
 'HIGH', 'SUBMITTED', '2026-12-06', '2026-11-30 18:30:00', NULL, 12.0, 10.0, NULL, NULL, '数据,同步'),
(@tenant_id, @p_web, 'TSK-2026-013', NULL, '官网文案终稿',
 '首屏、功能、客户案例三段文案定稿，法务合规过审', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'HIGH', 'SUBMITTED', '2026-12-03', '2026-12-01 08:50:00', NULL, 8.0, 7.0, NULL, NULL, '文案,官网'),
(@tenant_id, @p_web, 'TSK-2026-014', NULL, '官网页脚合规文本',
 '隐私政策、Cookie 声明、备案信息三处更新', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 'NORMAL', 'TODO', '2026-12-05', NULL, NULL, 4.0, NULL, NULL, NULL, '合规,官网'),
(@tenant_id, @p_growth, 'TSK-2026-015', NULL, '增长实验指标口径定义',
 '注册、激活、留存三个核心指标口径与埋点对齐', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='xu.che@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'HIGH', 'DOING', '2026-12-04', NULL, NULL, 6.0, 4.0, NULL, NULL, '增长,指标'),
(@tenant_id, @p_legal, 'TSK-2026-016', NULL, '框架合同条款审查清单',
 '覆盖付款、违约、知识产权、保密四类条款', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
 'NORMAL', 'DOING', '2026-12-08', NULL, NULL, 10.0, 4.5, NULL, NULL, '法务,合同'),
(@tenant_id, @p_contract, 'TSK-2026-017', NULL, '违约责任条款审查',
 '逐条比对模板与实际合同差异，标注高风险项', 
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhao.ming@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='gu.xiaoman@xingzhou.com'),
 'HIGH', 'TODO', '2026-12-06', NULL, NULL, 8.0, NULL, NULL, NULL, '法务,风险')
ON DUPLICATE KEY UPDATE task_title = VALUES(task_title), assignee_id = VALUES(assignee_id),
    verifier_id = VALUES(verifier_id), priority = VALUES(priority), status = VALUES(status),
    due_date = VALUES(due_date), submitted_at = VALUES(submitted_at), verified_at = VALUES(verified_at),
    estimate_hours = VALUES(estimate_hours), actual_hours = VALUES(actual_hours),
    blocked_reason = VALUES(blocked_reason), completed_at = VALUES(completed_at), labels = VALUES(labels);

-- 完成条件：每个任务至少 1 条必选（02-verify 会检查）
INSERT IGNORE INTO task_condition (tenant_id, task_id, content, required, checked, sort_no)
SELECT @tenant_id, t.id, v.content, 1, v.checked, v.sort_no
FROM task t
JOIN (
    SELECT '项目模板与阶段生成' AS title, '4 个阶段全部生成且负责人已设置' AS content, 1 AS checked, 10 AS sort_no
    UNION ALL SELECT '项目模板与阶段生成', '权限继承与模板版本一致，差异可对比', 1, 20
    UNION ALL SELECT '整理「需求与原型」阶段验收材料', '需求文档与原型链接齐全', 1, 10
    UNION ALL SELECT '整理「需求与原型」阶段验收材料', '评审记录含结论与待办', 1, 20
    UNION ALL SELECT '首页信息流改版', '首屏加载 ≤1.5s（真机 4G）', 1, 10
    UNION ALL SELECT '首页信息流改版', '空态、加载态、错误态齐全', 1, 20
    UNION ALL SELECT '个人主页资料编辑', '头像/昵称/简介可保存并回显', 1, 10
    UNION ALL SELECT '商品详情页联调', '商品/库存/评价三接口联通', 1, 10
    UNION ALL SELECT '商品详情页联调', '空态与错误码有兜底提示', 1, 20
    UNION ALL SELECT '搜索筛选接口', '三维筛选结果正确且可组合', 1, 10
    UNION ALL SELECT '搜索筛选接口', 'P95 ≤200ms（10 万条数据）', 1, 20
    UNION ALL SELECT '下单主链路回归', '四条路径全部通过', 1, 10
    UNION ALL SELECT '下单主链路回归', '回归报告含失败用例与复现步骤', 1, 20
    UNION ALL SELECT '订单状态机设计', '8 状态 / 14 迁移全部有定义', 1, 10
    UNION ALL SELECT '站内信未读计数', '未读数与列表一致', 1, 10
    UNION ALL SELECT '星图 App 接口网关搭建', '鉴权、限流、灰度三能力可用', 1, 10
    UNION ALL SELECT '星图 App 接口网关搭建', '接入 3 个后端服务并压测通过', 1, 20
    UNION ALL SELECT '登录页改版', '双通道登录可用，视觉走查通过', 1, 10
    UNION ALL SELECT '数据同步脚本', '三源增量同步成功且可重试', 1, 10
    UNION ALL SELECT '数据同步脚本', '失败告警与补偿脚本就绪', 1, 20
    UNION ALL SELECT '官网文案终稿', '三段文案定稿并过合规', 1, 10
    UNION ALL SELECT '官网页脚合规文本', '三处文本更新并上线', 1, 10
    UNION ALL SELECT '增长实验指标口径定义', '三指标口径书面确认', 1, 10
    UNION ALL SELECT '框架合同条款审查清单', '四类条款清单齐全', 1, 10
    UNION ALL SELECT '违约责任条款审查', '高风险项全部标注并给建议', 1, 10
) v ON v.title = t.task_title
WHERE t.tenant_id = @tenant_id;

-- 任务事件流
INSERT IGNORE INTO task_event (tenant_id, task_id, event_type, operator_id, before_value, after_value, detail, create_time)
SELECT @tenant_id, t.id, 'CREATE',
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
       NULL, 'TODO', '创建任务并设置完成条件', '2026-11-25 10:00:00'
FROM task t
WHERE t.tenant_id = @tenant_id AND t.task_no = 'TSK-2026-007'
  AND NOT EXISTS (SELECT 1 FROM task_event x WHERE x.task_id = t.id AND x.event_type = 'CREATE');

INSERT IGNORE INTO task_event (tenant_id, task_id, event_type, operator_id, before_value, after_value, detail, create_time)
SELECT @tenant_id, t.id, 'SUBMIT',
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='li.ke@xingzhou.com'),
       'DOING', 'SUBMITTED', '提交验收，2 条完成条件已勾选', '2026-12-01 10:40:00'
FROM task t
WHERE t.tenant_id = @tenant_id AND t.task_no = 'TSK-2026-007'
  AND NOT EXISTS (SELECT 1 FROM task_event x WHERE x.task_id = t.id AND x.event_type = 'SUBMIT');

INSERT IGNORE INTO task_event (tenant_id, task_id, event_type, operator_id, before_value, after_value, detail, create_time)
SELECT @tenant_id, t.id, 'VERIFY',
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
       'SUBMITTED', 'DONE', '验收通过', '2026-11-29 10:05:00'
FROM task t
WHERE t.tenant_id = @tenant_id AND t.task_no = 'TSK-2026-001'
  AND NOT EXISTS (SELECT 1 FROM task_event x WHERE x.task_id = t.id AND x.event_type = 'VERIFY');

-- 周计划 / 日计划（2026-11-30 当周）
INSERT INTO week_plan (tenant_id, project_id, phase_id, member_id, week_start, content, planned_hours, capacity_hours, status)
SELECT @tenant_id, v.project_id, NULL,
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email=v.email),
       '2026-11-30', v.content, v.planned_hours, 40, v.status
FROM (
    SELECT @p_campus AS project_id, 'lin.zhiyuan@xingzhou.com' AS email, '验收材料整理、里程碑评审' AS content, 18.0 AS planned_hours, 'SUBMITTED' AS status
    UNION ALL SELECT @p_campus, 'zhou.yuan@xingzhou.com',   '首页信息流改版、个人主页资料编辑', 24.0, 'SUBMITTED'
    UNION ALL SELECT @p_campus, 'zhao.ming@xingzhou.com',   '搜索筛选接口、搜索重构、未读计数', 32.0, 'SUBMITTED'
    UNION ALL SELECT @p_star,   'chen.fang@xingzhou.com',   '接口网关搭建、阶段拆分', 30.0, 'SUBMITTED'
    UNION ALL SELECT @p_web,    'su.wan@xingzhou.com',      '官网文案终稿、信息架构评审', 22.0, 'SUBMITTED'
) v
ON DUPLICATE KEY UPDATE content = VALUES(content), planned_hours = VALUES(planned_hours), status = VALUES(status);

INSERT INTO daily_plan (tenant_id, week_plan_id, member_id, plan_date, content, report, planned_hours, actual_hours, status)
SELECT @tenant_id, w.id,
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com'),
       '2026-12-01', '首页信息流改版、商品详情页联调', '首页联调完成 70%，详情页接口待后端补字段', 8.0, 7.5, 'SUBMITTED'
FROM week_plan w
JOIN project p ON p.id = w.project_id
WHERE w.tenant_id = @tenant_id AND p.project_code = 'PRJ-2026-001'
  AND w.member_id = (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='zhou.yuan@xingzhou.com')
ON DUPLICATE KEY UPDATE content = VALUES(content), report = VALUES(report),
    planned_hours = VALUES(planned_hours), actual_hours = VALUES(actual_hours), status = VALUES(status);

-- ============================================================================
-- 9.1 任务依赖：甘特与关键路径的数据基础
-- 只能挡自依赖与两跳成环，多跳（A→B→C→A）由服务层 DFS 检测
-- ============================================================================
INSERT IGNORE INTO task_dependency (tenant_id, project_id, task_id, depends_on_task_id, dependency_type, lag_days)
SELECT @tenant_id, t.project_id, t.id, d.id, v.dep_type, v.lag_days
FROM (
    SELECT 'TSK-2026-002' AS task_no, 'TSK-2026-001' AS dep_no, 'FS' AS dep_type, 0 AS lag_days
    UNION ALL SELECT 'TSK-2026-007', 'TSK-2026-008', 'FS', 0
    UNION ALL SELECT 'TSK-2026-007', 'TSK-2026-006', 'FS', 1
    UNION ALL SELECT 'TSK-2026-014', 'TSK-2026-013', 'FS', 0
) v
JOIN task t ON t.tenant_id = @tenant_id AND t.task_no = v.task_no AND t.is_deleted = 0
JOIN task d ON d.tenant_id = @tenant_id AND d.task_no = v.dep_no AND d.is_deleted = 0;

-- ============================================================================
-- 9.2 计划条目：把任务真正挂进周/日计划
-- 此前"本周做哪几个任务"只能写在 week_plan.content 文本里，无法按任务汇总工时
-- 周计划按 (成员, 项目, 周一) 定位；日计划按 (成员, 日期) 定位
-- 约束：条目工时合计不得超过计划本身的 planned_hours（02-verify.sql 有校验）
-- ============================================================================
INSERT IGNORE INTO plan_item (tenant_id, project_id, plan_level, plan_id, task_id, member_id, planned_hours, sort_no)
SELECT @tenant_id, t.project_id, 'WEEK', w.id, t.id, w.member_id, v.hours, v.sort_no
FROM (
    SELECT 'lin.zhiyuan@xingzhou.com' AS email, 'PRJ-2026-001' AS project_code, 'TSK-2026-002' AS task_no, 6.0 AS hours, 10 AS sort_no
    UNION ALL SELECT 'zhou.yuan@xingzhou.com', 'PRJ-2026-001', 'TSK-2026-003', 12.0, 10
    UNION ALL SELECT 'zhou.yuan@xingzhou.com', 'PRJ-2026-001', 'TSK-2026-004',  8.0, 20
    UNION ALL SELECT 'zhao.ming@xingzhou.com', 'PRJ-2026-001', 'TSK-2026-006', 10.0, 10
    UNION ALL SELECT 'zhao.ming@xingzhou.com', 'PRJ-2026-001', 'TSK-2026-007', 12.0, 20
    UNION ALL SELECT 'chen.fang@xingzhou.com', 'PRJ-2026-002', 'TSK-2026-010',  8.0, 10
    UNION ALL SELECT 'su.wan@xingzhou.com',    'PRJ-2026-004', 'TSK-2026-013',  6.0, 10
) v
JOIN project p ON p.tenant_id = @tenant_id AND p.project_code = v.project_code
JOIN week_plan w ON w.tenant_id = @tenant_id AND w.project_id = p.id AND w.week_start = '2026-11-30'
                AND w.member_id = (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = v.email)
JOIN task t ON t.tenant_id = @tenant_id AND t.task_no = v.task_no AND t.is_deleted = 0;

INSERT IGNORE INTO plan_item (tenant_id, project_id, plan_level, plan_id, task_id, member_id, planned_hours, sort_no)
SELECT @tenant_id, t.project_id, 'DAY', d.id, t.id, d.member_id, v.hours, v.sort_no
FROM (
    SELECT 'TSK-2026-003' AS task_no, 4.0 AS hours, 10 AS sort_no
    UNION ALL SELECT 'TSK-2026-005', 3.0, 20
) v
JOIN daily_plan d ON d.tenant_id = @tenant_id AND d.plan_date = '2026-12-01'
                 AND d.member_id = (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'zhou.yuan@xingzhou.com')
JOIN task t ON t.tenant_id = @tenant_id AND t.task_no = v.task_no AND t.is_deleted = 0;

-- ============================================================================
-- 9.3 协作与内容：项目群、项目文件、项目文档
-- 只灌演示所需的最小集；会话与验证码属于运行时数据，不预置
-- ============================================================================
INSERT IGNORE INTO chat_channel (tenant_id, project_id, channel_code, channel_name, channel_type, status, created_by)
SELECT @tenant_id, @p_campus, 'group', '校园助手 · 项目群', 'PROJECT', 'ACTIVE',
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com');

SET @campus_channel = (SELECT id FROM chat_channel WHERE project_id = @p_campus AND channel_code = 'group');
SET @chat_seeded = (SELECT COUNT(*) FROM chat_message WHERE channel_id = @campus_channel);

INSERT INTO chat_message (tenant_id, project_id, channel_id, sender_id, msg_type, content, client_msg_id, create_time)
SELECT @tenant_id, @p_campus, @campus_channel, m.id, v.msg_type, v.content, v.client_msg_id, v.create_time
FROM (
    SELECT 'zhou.yuan@xingzhou.com' AS email, 'SYSTEM' AS msg_type, '群聊已创建，项目成员自动入群' AS content, NULL AS client_msg_id, '2026-11-30 09:00:00' AS create_time
    UNION ALL SELECT 'zhou.yuan@xingzhou.com', 'TEXT', '首页信息流改版今天进联调，先同步一版', 'SEED-MSG-001', '2026-11-30 09:15:00'
    UNION ALL SELECT 'li.ke@xingzhou.com',   'TEXT', '收到，验收用例我下午补齐', 'SEED-MSG-002', '2026-11-30 09:42:00'
    UNION ALL SELECT 'lin.zhiyuan@xingzhou.com', 'TEXT', '测试验收阶段本周收口，延期申请走审批', 'SEED-MSG-003', '2026-11-30 10:05:00'
) v
JOIN tenant_member m ON m.tenant_id = @tenant_id AND m.email = v.email
WHERE @chat_seeded = 0;

INSERT IGNORE INTO chat_read_cursor (tenant_id, channel_id, member_id, last_read_message_id, last_read_at)
SELECT @tenant_id, @campus_channel, m.id,
       (SELECT MAX(id) FROM chat_message WHERE channel_id = @campus_channel), '2026-11-30 10:10:00'
FROM tenant_member m
WHERE m.tenant_id = @tenant_id AND m.email = 'zhou.yuan@xingzhou.com';

INSERT IGNORE INTO project_folder (tenant_id, project_id, parent_id, folder_name, sort_no, created_by)
SELECT @tenant_id, @p_campus, 0, '需求文档', 10,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com')
UNION ALL
SELECT @tenant_id, @p_campus, 0, '验收材料', 20,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com');

SET @folder_req = (SELECT id FROM project_folder WHERE project_id = @p_campus AND parent_id = 0 AND folder_name = '需求文档');
SET @folder_acc = (SELECT id FROM project_folder WHERE project_id = @p_campus AND parent_id = 0 AND folder_name = '验收材料');

INSERT IGNORE INTO project_file (tenant_id, project_id, folder_id, file_name, file_ext, mime_type,
                                 file_size, file_hash, storage_key, version_no, uploader_id, status)
SELECT @tenant_id, @p_campus, @folder_req, '校园助手需求规格说明书.docx', 'docx',
       'application/vnd.openxmlformats-officedocument.wordprocessingml.document', 1048576,
       '9f2c1d7e4b8a6503c1e9f7a2b4d6c8e0f1a3b5c7d9e1f3a5b7c9d1e3f5a7b9c1',
       'tenant/1/project/1/file/req-spec-v2.docx', 2,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'), 'ACTIVE'
UNION ALL
SELECT @tenant_id, @p_campus, @folder_acc, '测试验收报告.xlsx', 'xlsx',
       'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', 262144,
       '3a7e9c1b5d2f4a6c8e0b2d4f6a8c0e2b4d6f8a0c2e4b6d8f0a2c4e6b8d0f2a4c',
       'tenant/1/project/1/file/accept-report-v1.xlsx', 1,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'li.ke@xingzhou.com'), 'ACTIVE';

SET @file_req = (SELECT id FROM project_file WHERE project_id = @p_campus AND folder_id = @folder_req AND file_name = '校园助手需求规格说明书.docx');
SET @file_acc = (SELECT id FROM project_file WHERE project_id = @p_campus AND folder_id = @folder_acc AND file_name = '测试验收报告.xlsx');

INSERT IGNORE INTO project_file_version (tenant_id, file_id, version_no, storage_key, file_size, uploader_id, change_note, create_time)
SELECT @tenant_id, @file_req, 1, 'tenant/1/project/1/file/req-spec-v1.docx', 980000,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'),
       '首版需求', '2026-09-05 14:00:00'
UNION ALL
SELECT @tenant_id, @file_req, 2, 'tenant/1/project/1/file/req-spec-v2.docx', 1048576,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'),
       '补充验收标准与埋点要求', '2026-10-12 16:30:00'
UNION ALL
SELECT @tenant_id, @file_acc, 1, 'tenant/1/project/1/file/accept-report-v1.xlsx', 262144,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'li.ke@xingzhou.com'),
       '阶段验收首版', '2026-11-30 18:20:00';

INSERT IGNORE INTO project_doc (tenant_id, project_id, parent_id, title, content_json, content_md, content_html,
                              status, version_no, editor_id, sort_no)
SELECT @tenant_id, @p_campus, 0, '项目交付规范',
       '{"type":"doc","content":[{"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"项目交付规范"}]},{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"验收标准"}]},{"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"必选完成条件全部勾选"}]}]},{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"验收人不能是任务负责人本人"}]}]}]}]}',
       '# 项目交付规范\n\n## 验收标准\n- 必选完成条件全部勾选\n- 验收人不能是任务负责人本人\n',
       '<h1>项目交付规范</h1>', 'PUBLISHED', 2,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'), 10
UNION ALL
SELECT @tenant_id, @p_campus, 0, '环境与账号清单',
       '{"type":"doc","content":[{"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"环境与账号清单"}]},{"type":"paragraph","content":[{"type":"text","text":"测试环境：test.xingzhou.local"}]}]}',
       '# 环境与账号清单\n\n| 环境 | 地址 |\n| --- | --- |\n| 测试 | test.xingzhou.local |\n',
       '<h1>环境与账号清单</h1>', 'DRAFT', 1,
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'zhou.yuan@xingzhou.com'), 20;

SET @wiki_spec = (SELECT id FROM project_doc WHERE project_id = @p_campus AND parent_id = 0 AND title = '项目交付规范');
SET @wiki_env = (SELECT id FROM project_doc WHERE project_id = @p_campus AND parent_id = 0 AND title = '环境与账号清单');

INSERT IGNORE INTO project_doc_version (tenant_id, doc_id, version_no, title, content_md, editor_id, change_note, create_time)
SELECT @tenant_id, @wiki_spec, 1, '项目交付规范',
       '# 项目交付规范\n\n## 验收标准\n- 必选完成条件全部勾选\n',
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'),
       '首版', '2026-09-18 11:00:00'
UNION ALL
SELECT @tenant_id, @wiki_spec, 2, '项目交付规范',
       '# 项目交付规范\n\n## 验收标准\n- 必选完成条件全部勾选\n- 验收人不能是任务负责人本人\n',
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com'),
       '补充验收人回避规则', '2026-10-20 15:10:00'
UNION ALL
SELECT @tenant_id, @wiki_env, 1, '环境与账号清单',
       '# 环境与账号清单\n\n| 环境 | 地址 |\n| --- | --- |\n| 测试 | test.xingzhou.local |\n',
       (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'zhou.yuan@xingzhou.com'),
       '首版', '2026-11-28 09:30:00';

-- ============================================================================
-- 9.4 通知模板：邮件/站内信文案统一走模板，代码里不拼文案
-- ============================================================================
INSERT IGNORE INTO notification_template (template_code, template_name, scene, channel,
                                          title_tpl, content_tpl, variables_json, status)
VALUES ('TASK_ASSIGNED', '任务指派通知', 'TASK', 'IN_APP',
        '任务指派给你：${taskTitle}',
        '${assignerName} 把「${taskTitle}」指派给你，截止 ${dueDate}。',
        '{"taskTitle":"任务标题","assignerName":"指派人","dueDate":"截止日期"}', 1),
       ('TASK_VERIFY_REJECTED', '任务退回通知', 'TASK', 'IN_APP',
        '任务被退回：${taskTitle}',
        '验收人 ${verifierName} 退回了「${taskTitle}」，原因：${reason}。',
        '{"taskTitle":"任务标题","verifierName":"验收人","reason":"退回原因"}', 1),
       ('PHASE_RETRO_READY', '阶段复盘已生成', 'PHASE', 'IN_APP',
        '阶段「${phaseName}」复盘页已生成',
        '「${phaseName}」验收通过，系统已按模板生成复盘页，请补充结论。',
        '{"phaseName":"阶段名称"}', 1),
       ('DUNNING_T3', '续费提醒（到期前 3 天）', 'BILLING', 'EMAIL',
        '【TeamCollab】${tenantName} 的订阅将于 ${periodEnd} 到期',
        '${tenantName} 的 ${planName} 将于 ${periodEnd} 到期，席位 ${seatCount}，应付 ${amount} 元。',
        '{"tenantName":"团队名称","planName":"套餐","periodEnd":"到期日","seatCount":"席位数","amount":"金额"}', 1),
       ('OFFBOARD_READY', '数据包已就绪', 'OFFBOARD', 'EMAIL',
        '【TeamCollab】${tenantName} 的数据包已生成',
        '数据包已生成，${expireAt} 前可下载，逾期将自动删除。',
        '{"tenantName":"团队名称","expireAt":"过期时间"}', 1);

-- ============================================================================
-- 10. 商业化：订单、支付回调、退款、发票、优惠券
-- ============================================================================
INSERT INTO subscription_order (order_no, tenant_id, order_type, plan_code, plan_version, billing_months,
                                seat_count, seat_unit_price, extra_seat_count, subtotal, discount, coupon_amount,
                                tax_amount, amount, payable_amount, currency, channel, trade_no, status,
                                grant_status, paid_time, period_start, period_end, idempotency_key) VALUES
('ORD-20261126-015', @tenant_id, 'NEW',         'BUSINESS', 1,  1, 12, 41.58, 0,  499.00,   0.00, 0.00, 0.00,  499.00,  499.00, 'CNY', 'WECHAT', 'WX20261126000015', 'EFFECTIVE', 'GRANTED', '2026-08-12 09:18:00', '2026-08-12', '2026-12-20', 'IDEM-ORD-20261126-015'),
('ORD-20261128-022', @tenant_id, 'SEAT_EXPAND', 'BUSINESS', 1,  1,  2, 20.00, 2,   40.00,   0.00, 0.00, 0.00,   40.00,   40.00, 'CNY', 'WECHAT', 'WX20261128000022', 'PAID',      'GRANTED', '2026-11-28 14:06:00', '2026-11-28', '2026-12-20', 'IDEM-ORD-20261128-022'),
('ORD-20261129-028', @tenant_id, 'SEAT_EXPAND', 'BUSINESS', 1,  1,  5, 20.00, 5,  100.00,   0.00, 0.00, 0.00,  100.00,  100.00, 'CNY', 'ALIPAY', 'AL20261129000028', 'PAID',      'GRANTED', '2026-11-29 10:22:00', '2026-11-29', '2026-12-20', 'IDEM-ORD-20261129-028'),
('ORD-20261130-031', @tenant_id, 'RENEW',       'BUSINESS', 1, 12, 12, 499.00, 0, 5988.00, 1197.60, 0.00, 0.00, 4790.40, 4790.40, 'CNY', 'BANK',   'BK20261130000031', 'PAID',      'GRANTED', '2026-11-30 09:40:00', '2026-12-21', '2027-12-20', 'IDEM-ORD-20261130-031'),
('ORD-20261130-036', @tenant_id, 'NEW',         'TEAM',     1,  1, 10, 19.90, 0,  199.00,   0.00, 0.00, 0.00,  199.00,  199.00, 'CNY', 'WECHAT', NULL,               'PENDING',   'PENDING', NULL,                  NULL,         NULL,         'IDEM-ORD-20261130-036')
ON DUPLICATE KEY UPDATE order_type = VALUES(order_type), seat_count = VALUES(seat_count),
    subtotal = VALUES(subtotal), discount = VALUES(discount), coupon_amount = VALUES(coupon_amount),
    amount = VALUES(amount), payable_amount = VALUES(payable_amount), status = VALUES(status),
    grant_status = VALUES(grant_status), paid_time = VALUES(paid_time),
    period_start = VALUES(period_start), period_end = VALUES(period_end);

INSERT IGNORE INTO order_event (tenant_id, order_no, event_type, from_status, to_status, operator_type, operator_id, payload, create_time)
SELECT @tenant_id, o.order_no, e.event_type, e.from_status, e.to_status, e.operator_type,
       CASE WHEN e.operator_type = 'TENANT_MEMBER'
            THEN (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com')
            WHEN e.operator_type = 'PLATFORM_ADMIN'
            THEN (SELECT id FROM platform_admin WHERE username = 'support') END,
       e.payload, e.create_time
FROM subscription_order o
JOIN (
    SELECT 'ORD-20261126-015' AS order_no, 'CREATE'      AS event_type, NULL      AS from_status, 'CREATED'   AS to_status, 'TENANT_MEMBER'  AS operator_type, '{"plan":"BUSINESS","seats":12}' AS payload, '2026-08-12 09:10:00' AS create_time
    UNION ALL SELECT 'ORD-20261126-015', 'PAY_SUCCESS', 'PENDING',  'PAID',      'CHANNEL',        '{"channel":"WECHAT"}',        '2026-08-12 09:18:00'
    UNION ALL SELECT 'ORD-20261126-015', 'GRANT',       'PAID',     'EFFECTIVE', 'SYSTEM',         '{"subscription_seq":1}',      '2026-08-12 09:18:30'
    UNION ALL SELECT 'ORD-20261128-022', 'PAY_SUCCESS', 'PENDING',  'PAID',      'CHANNEL',        '{"channel":"WECHAT"}',        '2026-11-28 14:06:00'
    UNION ALL SELECT 'ORD-20261129-028', 'PAY_SUCCESS', 'PENDING',  'PAID',      'CHANNEL',        '{"channel":"ALIPAY"}',        '2026-11-29 10:22:00'
    UNION ALL SELECT 'ORD-20261130-031', 'PAY_SUCCESS', 'PENDING',  'PAID',      'CHANNEL',        '{"channel":"BANK"}',          '2026-11-30 09:40:00'
) e ON e.order_no = o.order_no
WHERE o.tenant_id = @tenant_id
  AND NOT EXISTS (SELECT 1 FROM order_event x WHERE x.order_no = e.order_no AND x.event_type = e.event_type);

INSERT INTO payment_notify (order_no, channel, trade_no, amount, currency, raw_body, verify_pass, processed, processed_at) VALUES
('ORD-20261126-015', 'WECHAT', 'WX20261126000015',  499.00, 'CNY', '{"result_code":"SUCCESS","out_trade_no":"ORD-20261126-015"}', 1, 1, '2026-11-26 09:18:00'),
('ORD-20261128-022', 'WECHAT', 'WX20261128000022',   40.00, 'CNY', '{"result_code":"SUCCESS","out_trade_no":"ORD-20261128-022"}', 1, 1, '2026-11-28 14:06:00'),
('ORD-20261129-028', 'ALIPAY', 'AL20261129000028',  100.00, 'CNY', '{"trade_status":"TRADE_SUCCESS","out_trade_no":"ORD-20261129-028"}', 1, 1, '2026-11-29 10:22:00'),
('ORD-20261130-031', 'BANK',   'BK20261130000031', 4790.40, 'CNY', '{"status":"SUCCESS","orderNo":"ORD-20261130-031"}', 1, 1, '2026-11-30 09:40:00')
ON DUPLICATE KEY UPDATE amount = VALUES(amount), verify_pass = VALUES(verify_pass),
    processed = VALUES(processed), processed_at = VALUES(processed_at);

-- 退款 3 笔：已退、已驳回、退款中；客服初审与超管终审必须是两个平台账号
INSERT INTO refund_order (refund_no, order_no, tenant_id, subscription_id, amount, refund_amount,
                          used_amount, discount_back, coupon_amount, fee, reason, reason_code, note, way,
                          status, applicant_type, applicant_id, reviewer_id, approver_id, refund_trade_no,
                          applied_time, reviewed_time, approved_time, refunded_time, reject_reason) VALUES
('RF-20261127-001', 'ORD-20261126-015', @tenant_id,
 (SELECT id FROM tenant_subscription WHERE tenant_id = @tenant_id AND seq = 1),
 83.17, 83.17, 415.83, 0.00, 0.00, 0.00,
 '试用期升级后重复购买，申请退差额', 'DUPLICATE', '已核对支付流水，同一时段仅应计费一次', 'ORIGINAL',
 'REFUNDED',
 'TENANT_MEMBER',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM platform_admin WHERE username='support'),
 (SELECT id FROM platform_admin WHERE username='admin'),
 'WXRF20261127000001', '2026-11-27 10:00:00', '2026-11-27 11:20:00', '2026-11-27 14:05:00', '2026-11-28 09:30:00', NULL),
('RF-20261128-002', 'ORD-20261128-022', @tenant_id,
 (SELECT id FROM tenant_subscription WHERE tenant_id = @tenant_id AND seq = 1),
 40.00, 0.00, 40.00, 0.00, 0.00, 0.00,
 '扩席后成员未到岗，申请退 2 席', 'CANCEL', '席位已实际使用 3 天', 'ORIGINAL',
 'REJECTED',
 'TENANT_MEMBER',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM platform_admin WHERE username='support'),
 NULL,
 NULL, '2026-11-28 16:00:00', '2026-11-28 17:10:00', NULL, NULL, '席位已生效并使用，不符合退款条件'),
('RF-20261130-007', 'ORD-20261130-031', @tenant_id,
 (SELECT id FROM tenant_subscription WHERE tenant_id = @tenant_id AND seq = 1),
 415.83, 398.33, 17.50, 0.00, 0.00, 0.00,
 '续费后团队缩减，申请按未使用时长退部分年费', 'SERVICE', '已提交组织调整说明，客服初审通过', 'ORIGINAL',
 'REFUNDING',
 'TENANT_MEMBER',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 (SELECT id FROM platform_admin WHERE username='support'),
 (SELECT id FROM platform_admin WHERE username='admin'),
 NULL, '2026-11-30 15:20:00', '2026-11-30 16:05:00', '2026-12-01 09:10:00', NULL, NULL)
ON DUPLICATE KEY UPDATE amount = VALUES(amount), refund_amount = VALUES(refund_amount),
    status = VALUES(status), reviewer_id = VALUES(reviewer_id), approver_id = VALUES(approver_id),
    reviewed_time = VALUES(reviewed_time), approved_time = VALUES(approved_time),
    refunded_time = VALUES(refunded_time), reject_reason = VALUES(reject_reason);

INSERT IGNORE INTO refund_event (tenant_id, refund_no, event_type, from_status, to_status, operator_type, operator_id, payload, create_time)
SELECT @tenant_id, r.refund_no, e.event_type, e.from_status, e.to_status, e.operator_type,
       CASE WHEN e.operator_type = 'TENANT_MEMBER'
            THEN (SELECT id FROM tenant_member WHERE tenant_id = @tenant_id AND email = 'lin.zhiyuan@xingzhou.com')
            WHEN e.operator_type = 'PLATFORM_ADMIN'
            THEN (SELECT id FROM platform_admin WHERE username = e.operator_name) END,
       e.payload, e.create_time
FROM refund_order r
JOIN (
    SELECT 'RF-20261130-007' AS refund_no, 'APPLY'   AS event_type, NULL        AS from_status, 'APPLIED'   AS to_status, 'TENANT_MEMBER' AS operator_type, NULL      AS operator_name, '{"reason_code":"SERVICE"}' AS payload, '2026-11-30 15:20:00' AS create_time
    UNION ALL SELECT 'RF-20261130-007', 'REVIEW',  'APPLIED',   'REVIEWING', 'PLATFORM_ADMIN', 'support', '{"result":"PASS","refund_amount":398.33}', '2026-11-30 16:05:00'
    UNION ALL SELECT 'RF-20261130-007', 'APPROVE', 'REVIEWING', 'APPROVED',  'PLATFORM_ADMIN', 'admin',   '{"result":"PASS","refund_amount":398.33}', '2026-12-01 09:10:00'
    UNION ALL SELECT 'RF-20261130-007', 'REFUND',  'APPROVED',  'REFUNDING', 'SYSTEM',         NULL,      '{"channel":"WECHAT"}',                    '2026-12-01 09:12:00'
    UNION ALL SELECT 'RF-20261127-001', 'REFUND',  'REFUNDING', 'REFUNDED',  'CHANNEL',        NULL,      '{"refund_trade_no":"WXRF20261127000001"}', '2026-11-28 09:30:00'
    UNION ALL SELECT 'RF-20261128-002', 'REJECT',  'REVIEWING', 'REJECTED',  'PLATFORM_ADMIN', 'support', '{"reason":"席位已生效并使用"}',           '2026-11-28 17:10:00'
) e ON e.refund_no = r.refund_no
WHERE r.tenant_id = @tenant_id
  AND NOT EXISTS (SELECT 1 FROM refund_event x WHERE x.refund_no = e.refund_no AND x.event_type = e.event_type);

INSERT INTO invoice (tenant_id, order_no, invoice_no, invoice_type, title, tax_no, amount, tax_rate, tax_amount, status, issued_time) VALUES
(@tenant_id, 'ORD-20261126-015', 'INV-20261126-0001', 'SPECIAL', '星舟科技（上海）有限公司', '91310000MA1FL8XX2K',  499.00, 6.00, 28.25, 'ISSUED', '2026-11-26 15:00:00'),
(@tenant_id, 'ORD-20261130-031', 'INV-20261130-0031', 'SPECIAL', '星舟科技（上海）有限公司', '91310000MA1FL8XX2K', 4790.40, 6.00, 271.16, 'ISSUED', '2026-11-30 16:30:00')
ON DUPLICATE KEY UPDATE amount = VALUES(amount), status = VALUES(status), issued_time = VALUES(issued_time);

INSERT INTO coupon (code, coupon_type, discount_value, min_amount, max_discount, applies_to,
                    quota, used, start_time, end_time, status) VALUES
('NEWYEAR2027', 'AMOUNT', 200.00, 1000.00, NULL, '["BUSINESS","ENTERPRISE"]', 100, 0, '2026-12-01 00:00:00', '2027-01-31 23:59:59', 'ACTIVE')
ON DUPLICATE KEY UPDATE discount_value = VALUES(discount_value), min_amount = VALUES(min_amount),
    start_time = VALUES(start_time), end_time = VALUES(end_time), status = VALUES(status);

-- ============================================================================
-- 11. 客服：工单、回复、只读授权
-- ============================================================================
INSERT INTO support_ticket (tenant_id, ticket_no, category, title, content, priority, status,
                            submitter_id, submitter_type, assignee_id, need_grant, first_response_at,
                            resolve_due_at, sla_status, csat, related_order_no, resolve_time, close_time) VALUES
(@tenant_id, 'TK-20261128-003', 'PERMISSION', '新成员看不到「星图 App」项目',
 '江宁接受邀请后看不到被授权的两个项目，请协助排查。',
 'NORMAL', 'OPEN',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'), 'TENANT_MEMBER',
 (SELECT id FROM platform_admin WHERE username='support'), 0, NULL, '2026-12-02 18:00:00', 'NORMAL', NULL, NULL, NULL, NULL),
(@tenant_id, 'TK-20261129-002', 'BILLING', '续费退款进度咨询',
 'RF-20261130-007 已提交，想确认预计到账时间与发票红冲安排。',
 'HIGH', 'PROCESSING',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'), 'TENANT_MEMBER',
 (SELECT id FROM platform_admin WHERE username='support'), 0, '2026-11-29 10:15:00',
 '2026-11-29 18:00:00', 'AT_RISK', NULL, 'ORD-20261130-031', NULL, NULL),
(@tenant_id, 'TK-20261130-001', 'ACCOUNT', '邀请邮件未收到',
 '顾言的邀请邮件在收件箱与垃圾箱都没有找到，请重发。',
 'NORMAL', 'RESOLVED',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'), 'TENANT_MEMBER',
 (SELECT id FROM platform_admin WHERE username='support'), 0, '2026-11-30 09:05:00',
 '2026-11-30 17:00:00', 'NORMAL', 5, NULL, '2026-11-30 09:40:00', NULL)
ON DUPLICATE KEY UPDATE status = VALUES(status), assignee_id = VALUES(assignee_id),
    first_response_at = VALUES(first_response_at), sla_status = VALUES(sla_status),
    csat = VALUES(csat), resolve_time = VALUES(resolve_time);

INSERT IGNORE INTO support_ticket_reply (tenant_id, ticket_id, sender_id, sender_type, content, is_internal, create_time)
SELECT @tenant_id, t.id, v.sender_id, v.sender_type, v.content, v.is_internal, v.create_time
FROM support_ticket t
JOIN (
    SELECT 'TK-20261130-001' AS ticket_no,
           (SELECT id FROM platform_admin WHERE username='support') AS sender_id,
           'PLATFORM_ADMIN' AS sender_type,
           '已重发邀请邮件，并核对收件域名 SPF 记录正常，请查收。' AS content,
           0 AS is_internal, '2026-11-30 09:40:00' AS create_time
    UNION ALL SELECT 'TK-20261130-001',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
           'TENANT_MEMBER', '已收到，顾言可以正常登录，谢谢。', 0, '2026-11-30 10:05:00'
    UNION ALL SELECT 'TK-20261129-002',
           (SELECT id FROM platform_admin WHERE username='support'),
           'PLATFORM_ADMIN', '退款已进入渠道处理，预计 T+1 到账；发票将在退款成功后红冲。', 0, '2026-11-29 10:15:00'
    UNION ALL SELECT 'TK-20261129-002',
           (SELECT id FROM platform_admin WHERE username='admin'),
           'PLATFORM_ADMIN', '已终审通过，金额 398.33，按未使用时长折算。', 1, '2026-12-01 09:10:00'
) v ON v.ticket_no = t.ticket_no
WHERE t.tenant_id = @tenant_id;

INSERT INTO support_grant (tenant_id, ticket_id, grantee_id, granter_id, scope, reason, request_status,
                           requested_by, approved_by, approved_at, effective_from, effective_to, status) VALUES
(@tenant_id,
 (SELECT id FROM support_ticket WHERE ticket_no='TK-20261129-002'),
 (SELECT id FROM platform_admin WHERE username='support'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 'order:read,invoice:read',
 '核对退款单与原订单的支付流水，确认折算金额',
 'ACTIVE',
 (SELECT id FROM platform_admin WHERE username='support'),
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
 '2026-11-29 10:20:00', '2026-11-29 10:20:00', '2026-11-30 10:20:00', 'ACTIVE')
ON DUPLICATE KEY UPDATE scope = VALUES(scope), request_status = VALUES(request_status),
    effective_from = VALUES(effective_from), effective_to = VALUES(effective_to), status = VALUES(status);

-- ============================================================================
-- 12. 审计、通知、附件、outbox
-- ============================================================================
SET @seed_logged = (SELECT COUNT(*) FROM operation_log);
INSERT IGNORE INTO operation_log (log_type, tenant_id, actor_type, actor_id, action, object_type, object_id,
                                  result, ip, trace_id, remark, create_time)
SELECT @tenant_id, v.tenant_id, v.actor_type, v.actor_id, v.action, v.object_type, v.object_id,
       'SUCCESS', v.ip, v.trace_id, v.remark, v.create_time
FROM (
    SELECT @tenant_id AS tenant_id, 'PLATFORM_ADMIN' AS actor_type,
           (SELECT id FROM platform_admin WHERE username='support') AS actor_id,
           'TENANT_CREATE' AS action, 'TENANT' AS object_type, @tenant_id AS object_id,
           '10.20.31.8' AS ip, 'tr-20261126-0001' AS trace_id,
           '客服顾棠受理开通申请并完成初始化' AS remark, '2026-08-12 09:15:00' AS create_time
    UNION ALL SELECT @tenant_id, 'TENANT_MEMBER',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
           'PROJECT_CREATE', 'PROJECT', @p_campus, '10.20.31.21', 'tr-20260901-0007',
           '组长林知远直接创建项目「校园二手交易平台」', '2026-09-01 10:00:00'
    UNION ALL SELECT @tenant_id, 'TENANT_MEMBER',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='chen.fang@xingzhou.com'),
           'PROJECT_APPLY', 'PROJECT_APPLY', 1, '10.20.31.33', 'tr-20261018-0012',
           '成员陈放申请创建项目，等待审批', '2026-10-18 14:20:00'
    UNION ALL SELECT @tenant_id, 'PLATFORM_ADMIN',
           (SELECT id FROM platform_admin WHERE username='support'),
           'REFUND_REVIEW', 'REFUND', (SELECT id FROM refund_order WHERE refund_no='RF-20261130-007'),
           '10.20.31.8', 'tr-20261130-0031', '客服初审通过，核验订单与支付流水一致', '2026-11-30 16:05:00'
    UNION ALL SELECT @tenant_id, 'PLATFORM_ADMIN',
           (SELECT id FROM platform_admin WHERE username='admin'),
           'REFUND_APPROVE', 'REFUND', (SELECT id FROM refund_order WHERE refund_no='RF-20261130-007'),
           '10.20.31.5', 'tr-20261201-0002', '超管终审通过，应退 398.33，原路退回', '2026-12-01 09:10:00'
    UNION ALL SELECT @tenant_id, 'TENANT_MEMBER',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'),
           'GRANT_APPROVE', 'SUPPORT_GRANT', 1, '10.20.31.21', 'tr-20261129-0018',
           '组长批准客服只读授权 24 小时，范围 order:read,invoice:read', '2026-11-29 10:20:00'
    UNION ALL SELECT @tenant_id, 'TENANT_MEMBER',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='li.ke@xingzhou.com'),
           'TASK_SUBMIT', 'TASK', (SELECT id FROM task WHERE task_title='下单主链路回归'),
           '10.20.31.44', 'tr-20261201-0044', '提交任务待验收，勾选 2 条完成条件', '2026-12-01 10:40:00'
    UNION ALL SELECT @tenant_id, 'TENANT_MEMBER',
           (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='su.wan@xingzhou.com'),
           'TASK_VERIFY', 'TASK', (SELECT id FROM task WHERE task_title='项目模板与阶段生成'),
           '10.20.31.22', 'tr-20261129-0009', '验收通过', '2026-11-29 10:05:00'
    UNION ALL SELECT @tenant_id, 'SYSTEM', NULL,
           'ORDER_PAID', 'ORDER', (SELECT id FROM subscription_order WHERE order_no='ORD-20261130-031'),
           '127.0.0.1', 'tr-20261130-0031', '支付回调验签通过，权益快照已生成 seq=1', '2026-11-30 09:40:00'
    UNION ALL SELECT NULL, 'PLATFORM_ADMIN',
           (SELECT id FROM platform_admin WHERE username='admin'),
           'MENU_PUBLISH', 'PLATFORM_MENU', NULL, '10.20.31.5', 'tr-20261115-0003',
           '发布平台菜单 v1.3，10 项', '2026-11-15 20:00:00'
) v
WHERE @seed_logged = 0;

INSERT IGNORE INTO notification (tenant_id, event_id, receiver_id, title, content, channel, biz_type, biz_id, read_flag, send_status, sent_at)
SELECT @tenant_id, v.event_id,
       (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email=v.email),
       v.title, v.content, 'IN_APP', v.biz_type, v.biz_id, v.read_flag, v.send_status, v.sent_at
FROM (
    SELECT 'evt-20261130-refund-007' AS event_id, 'lin.zhiyuan@xingzhou.com' AS email,
           '退款已终审通过' AS title, 'RF-20261130-007 应退 ¥398.33，预计 T+1 到账' AS content,
           'REFUND' AS biz_type, (SELECT id FROM refund_order WHERE refund_no='RF-20261130-007') AS biz_id,
           0 AS read_flag, 'SENT' AS send_status, '2026-12-01 09:10:30' AS sent_at
    UNION ALL SELECT 'evt-20261201-task-submit', 'zhou.yuan@xingzhou.com',
           '有任务待你验收', '李可提交「下单主链路回归」待验收', 'TASK',
           (SELECT id FROM task WHERE task_title='下单主链路回归'), 0, 'SENT', '2026-12-01 10:40:30'
    UNION ALL SELECT 'evt-20261129-grant', 'gu.tang@teamcollab.local',
           '只读授权已批准', '星舟科技批准 24 小时只读授权（order:read,invoice:read）', 'SUPPORT_GRANT', 1, 1, 'SENT', '2026-11-29 10:20:30'
) v;

INSERT INTO attachment (tenant_id, biz_type, biz_id, file_name, object_key, file_size, mime_type, uploader_id) VALUES
(@tenant_id, 'TASK', (SELECT id FROM task WHERE task_title='下单主链路回归'),
 '下单主链路回归报告-20261201.pdf', 'tenant/1/task/regression/report-20261201.pdf', 842137, 'application/pdf',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='li.ke@xingzhou.com')),
(@tenant_id, 'SUPPORT_TICKET', (SELECT id FROM support_ticket WHERE ticket_no='TK-20261129-002'),
 '支付流水截图-20261129.png', 'tenant/1/ticket/TK-20261129-002/pay-flow.png', 318746, 'image/png',
 (SELECT id FROM tenant_member WHERE tenant_id=@tenant_id AND email='lin.zhiyuan@xingzhou.com'))
ON DUPLICATE KEY UPDATE file_name = VALUES(file_name), object_key = VALUES(object_key);

SET @seed_outbox = (SELECT COUNT(*) FROM outbox_event);
INSERT IGNORE INTO outbox_event (tenant_id, aggregate_type, aggregate_id, event_type, payload, status, retry_count)
SELECT @tenant_id, v.aggregate_type, v.aggregate_id, v.event_type, v.payload, v.status, 0
FROM (
    SELECT 'ORDER' AS aggregate_type, 'ORD-20261130-031' AS aggregate_id,
           'ORDER_PAID' AS event_type, '{"tenant_id":1,"order_no":"ORD-20261130-031","amount":4790.40}' AS payload,
           'SENT' AS status
    UNION ALL SELECT 'REFUND', 'RF-20261130-007', 'REFUND_APPROVED',
           '{"tenant_id":1,"refund_no":"RF-20261130-007","refund_amount":398.33}', 'SENT'
    UNION ALL SELECT 'TASK', '下单主链路回归', 'TASK_SUBMITTED',
           '{"tenant_id":1,"task_title":"下单主链路回归","assignee":"李可"}', 'PENDING'
) v
WHERE @seed_outbox = 0;

-- ============================================================================
-- 完成
-- ----------------------------------------------------------------------------
-- 权限口径：PLATFORM 34（超管 34 / 客服 27）、TENANT 27（OWNER 27 / ADMIN 24 /
--          MEMBER 12 / VIEWER 3）、PROJECT 18（LEAD 12 / MEMBER 9 / VIEWER 3）
-- 校验：执行 02-verify.sql，应输出 ALL PASS
-- ============================================================================
