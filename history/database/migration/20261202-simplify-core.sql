-- ============================================================================
-- 20261202 · 核心收敛
-- ----------------------------------------------------------------------------
-- 1) 租户角色只保留 TENANT_OWNER / TENANT_MEMBER，ADMIN / VIEWER 合并为 MEMBER
-- 2) 项目角色只保留 PROJECT_LEAD / PROJECT_MEMBER，观察员合并为成员
-- 3) 删除项目模板、角色模板、自定义角色模板
-- 4) 菜单只保留工作台/项目/任务/计划/群聊/成员/通知/客服，平台只保留租户/账号/工单
-- 适用于已有库；全新库直接执行 01-schema.sql + 03-seed.sql
-- ============================================================================

SET NAMES utf8mb4;
USE teamcollab;

-- ---------------------------------------------------------------------------
-- 1. 租户身份收敛
-- ---------------------------------------------------------------------------
UPDATE tenant_member
SET team_role = 'MEMBER'
WHERE team_role IN ('ADMIN', 'VIEWER');

UPDATE tenant_invite
SET team_role = 'MEMBER'
WHERE team_role IN ('ADMIN', 'VIEWER');

-- 确保两个内置角色存在
INSERT INTO tenant_role (tenant_id, role_code, role_name, role_type, data_scope, is_system, status, remark)
SELECT t.id, 'TENANT_OWNER', '组长 / 所有者', 'BUILTIN', 'TENANT', 1, 1,
       '唯一 OWNER：全团队 + 全部项目，可转让/解散，验收不可自验'
FROM tenant t WHERE t.is_deleted = 0
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), status = 1, is_deleted = 0;

INSERT INTO tenant_role (tenant_id, role_code, role_name, role_type, data_scope, is_system, status, remark)
SELECT t.id, 'TENANT_MEMBER', '团队成员', 'BUILTIN', 'SELF', 1, 1,
       '在被授权项目内执行任务、写计划、参与群聊'
FROM tenant t WHERE t.is_deleted = 0
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), status = 1, is_deleted = 0;

-- 把旧身份绑定迁到 MEMBER，重复绑定用 INSERT IGNORE 跳过
INSERT IGNORE INTO tenant_member_role (tenant_id, member_id, role_id)
SELECT mr.tenant_id, mr.member_id, member_role.id
FROM tenant_member_role mr
JOIN tenant_role old_role ON old_role.id = mr.role_id
JOIN tenant_role member_role ON member_role.tenant_id = mr.tenant_id AND member_role.role_code = 'TENANT_MEMBER'
WHERE old_role.role_code IN ('TENANT_ADMIN', 'TENANT_VIEWER');

DELETE mr FROM tenant_member_role mr
JOIN tenant_role r ON r.id = mr.role_id
WHERE r.role_code IN ('TENANT_ADMIN', 'TENANT_VIEWER');

DELETE FROM tenant_role_permission
WHERE role_id IN (SELECT id FROM tenant_role WHERE role_code IN ('TENANT_ADMIN', 'TENANT_VIEWER'));

DELETE FROM tenant_role_menu
WHERE role_id IN (SELECT id FROM tenant_role WHERE role_code IN ('TENANT_ADMIN', 'TENANT_VIEWER'));

UPDATE tenant_role
SET is_deleted = 1, status = 0
WHERE role_code IN ('TENANT_ADMIN', 'TENANT_VIEWER');

-- 组长权限保持全量；成员只保留日常协作权限
DELETE FROM tenant_role_permission
WHERE role_id IN (SELECT id FROM tenant_role WHERE role_code = 'TENANT_MEMBER' AND is_deleted = 0)
  AND perm_code NOT IN (
      'team:workbench:view','team:member:view','team:project:view',
      'team:plan:view','team:plan:manage','team:task:view',
      'team:attachment:upload','team:notification:view',
      'team:support:ticket:create','team:support:ticket:view','team:notice:view'
  );

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code)
SELECT r.tenant_id, r.id, p.perm_code
FROM tenant_role r JOIN permission p ON p.scope = 'TENANT'
WHERE r.role_code = 'TENANT_OWNER' AND r.is_deleted = 0;

-- ---------------------------------------------------------------------------
-- 2. 租户菜单收敛为 8 项
-- ---------------------------------------------------------------------------
DELETE rm FROM tenant_role_menu rm
JOIN tenant_menu m ON m.id = rm.menu_id
WHERE m.menu_code NOT IN (
    'team:workbench','team:projects','team:tasks','team:plans',
    'team:chat','team:members','team:notifications','team:support'
);

DELETE FROM tenant_menu
WHERE menu_code NOT IN (
    'team:workbench','team:projects','team:tasks','team:plans',
    'team:chat','team:members','team:notifications','team:support'
);

INSERT INTO tenant_menu (tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible)
SELECT t.id, x.menu_code, 0, x.menu_name, x.route_path, x.perm_code, x.sort_no, 1, 1
FROM tenant t
JOIN (
    SELECT 'team:workbench' AS menu_code, '工作台' AS menu_name, '/workbench' AS route_path, 'team:workbench:view' AS perm_code, 10 AS sort_no
    UNION ALL SELECT 'team:projects', '项目', '/projects', 'team:project:view', 20
    UNION ALL SELECT 'team:tasks', '任务', '/tasks', 'team:task:view', 30
    UNION ALL SELECT 'team:plans', '计划', '/plans', 'team:plan:view', 40
    UNION ALL SELECT 'team:chat', '团队群聊', '/chat', 'team:project:view', 50
    UNION ALL SELECT 'team:members', '成员', '/team/members', 'team:member:view', 60
    UNION ALL SELECT 'team:notifications', '通知', '/notices', 'team:notification:view', 70
    UNION ALL SELECT 'team:support', '客服工单', '/support', 'team:support:ticket:view', 80
) x
WHERE t.is_deleted = 0
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1, default_visible = 1;

INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.id, m.id, 1
FROM tenant_role r JOIN tenant_menu m ON m.tenant_id = r.tenant_id
WHERE r.role_code IN ('TENANT_OWNER', 'TENANT_MEMBER') AND r.is_deleted = 0;

-- ---------------------------------------------------------------------------
-- 3. 平台菜单收敛为 5 项
-- ---------------------------------------------------------------------------
DELETE rm FROM platform_role_menu rm
JOIN platform_menu m ON m.id = rm.menu_id
WHERE m.menu_code NOT IN (
    'platform:dashboard','platform:tenants','platform:onboarding','platform:admins','platform:tickets'
);

DELETE rm FROM platform_role_menu rm
JOIN platform_menu m ON m.id = rm.menu_id
WHERE m.menu_code IN ('platform:dashboard','platform:onboarding');

DELETE FROM platform_menu
WHERE menu_code NOT IN (
    'platform:tenants','platform:admins','platform:tickets'
);

INSERT INTO platform_menu (menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible)
VALUES
('platform:tenants',    0, '租户管理',     '/platform/tenants',    'platform:tenant:list',     20, 1),
('platform:admins',     0, '平台账号',     '/platform/admins',     'platform:admin:view',      40, 1),
('platform:tickets',    0, '客服工单台',   '/platform/tickets',    'platform:ticket:view',     50, 1)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1, is_deleted = 0;

INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN';

INSERT IGNORE INTO platform_role_menu (role_id, menu_id, visible)
SELECT r.id, m.id, 1
FROM platform_role r JOIN platform_menu m ON m.is_deleted = 0
WHERE r.role_code = 'PLATFORM_SUPPORT'
  AND m.menu_code IN ('platform:tenants','platform:tickets');

-- ---------------------------------------------------------------------------
-- 4. 项目角色收敛
-- ---------------------------------------------------------------------------
INSERT INTO project_role (tenant_id, project_id, role_code, role_name, role_type, data_scope,
                          source_role_code, template_version, is_customized, status, remark)
SELECT p.tenant_id, p.id, x.role_code, x.role_name, 'BUILTIN',
       IF(x.role_code = 'PROJECT_MEMBER', 'SELF', 'PROJECT'),
       x.role_code, 1, 0, 1, x.remark
FROM project p
JOIN (
    SELECT 'PROJECT_LEAD' AS role_code, '项目负责人' AS role_name, '拆阶段、派任务、验收；不可验收本人提交' AS remark
    UNION ALL SELECT 'PROJECT_MEMBER', '项目成员', '执行任务、提交完成条件、写周/日计划'
) x
WHERE p.is_deleted = 0
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), status = 1, is_deleted = 0;

-- 观察员成员全部并到项目成员
INSERT IGNORE INTO project_member_role (tenant_id, project_id, member_id, role_id)
SELECT mr.tenant_id, mr.project_id, mr.member_id, member_role.id
FROM project_member_role mr
JOIN project_role old_role ON old_role.id = mr.role_id
JOIN project_role member_role ON member_role.project_id = mr.project_id AND member_role.role_code = 'PROJECT_MEMBER'
WHERE old_role.role_code = 'PROJECT_VIEWER';

DELETE mr FROM project_member_role mr
JOIN project_role r ON r.id = mr.role_id
WHERE r.role_code = 'PROJECT_VIEWER';

DELETE FROM project_role_permission
WHERE role_id IN (SELECT id FROM project_role WHERE role_code = 'PROJECT_VIEWER');

DELETE FROM project_role_menu
WHERE role_id IN (SELECT id FROM project_role WHERE role_code = 'PROJECT_VIEWER');

UPDATE project_role
SET is_deleted = 1, status = 0
WHERE role_code = 'PROJECT_VIEWER';

-- 负责人补齐计划管理权限，否则组长建不了自己的周计划
INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code)
SELECT r.tenant_id, r.project_id, r.id, 'project:plan:manage'
FROM project_role r
WHERE r.role_code = 'PROJECT_LEAD' AND r.is_deleted = 0;

-- 项目菜单去掉角色、菜单、动态，只留概览/阶段/任务/计划/成员
DELETE rm FROM project_role_menu rm
JOIN project_menu m ON m.id = rm.menu_id
WHERE m.menu_code NOT IN ('project:overview','project:phases','project:tasks','project:plans','project:members');

DELETE FROM project_menu
WHERE menu_code NOT IN ('project:overview','project:phases','project:tasks','project:plans','project:members');

INSERT INTO project_menu (tenant_id, project_id, menu_code, parent_id, menu_name, route_path,
                          perm_code, sort_no, visible)
SELECT p.tenant_id, p.id, x.menu_code, 0, x.menu_name,
       CONCAT('/projects/', p.id, x.suffix), x.perm_code, x.sort_no, 1
FROM project p
JOIN (
    SELECT 'project:overview' AS menu_code, '概览' AS menu_name, '/overview' AS suffix, 'project:view' AS perm_code, 10 AS sort_no
    UNION ALL SELECT 'project:phases', '阶段', '/phases', 'project:phase:manage', 20
    UNION ALL SELECT 'project:tasks', '任务', '/tasks', 'project:task:view', 30
    UNION ALL SELECT 'project:plans', '计划', '/plans', 'project:plan:view', 40
    UNION ALL SELECT 'project:members', '成员', '/members', 'project:member:view', 50
) x
WHERE p.is_deleted = 0
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path),
    perm_code = VALUES(perm_code), sort_no = VALUES(sort_no), visible = 1;

INSERT IGNORE INTO project_role_menu (tenant_id, project_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.project_id, r.id, m.id, 1
FROM project_role r JOIN project_menu m ON m.project_id = r.project_id
WHERE r.role_code = 'PROJECT_LEAD' AND r.is_deleted = 0;

INSERT IGNORE INTO project_role_menu (tenant_id, project_id, role_id, menu_id, visible)
SELECT r.tenant_id, r.project_id, r.id, m.id, 1
FROM project_role r JOIN project_menu m ON m.project_id = r.project_id
WHERE r.role_code = 'PROJECT_MEMBER' AND r.is_deleted = 0
  AND m.menu_code IN ('project:overview','project:tasks','project:plans','project:members');

-- ---------------------------------------------------------------------------
-- 5. 删除模板与自定义角色数据
-- ---------------------------------------------------------------------------
UPDATE project SET template_id = NULL, template_version = 0, template_content_hash = NULL;
UPDATE project_apply SET template_id = NULL;

DELETE FROM project_template_role;
DELETE FROM project_template;
DELETE FROM tenant_role_template;
DELETE FROM role_template;
