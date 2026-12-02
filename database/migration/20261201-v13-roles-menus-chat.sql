-- V1.3 角色口径与页面菜单对齐
-- 1) 团队身份统一为 OWNER / ADMIN / MEMBER，观察员只保留为项目角色
-- 2) 补齐团队概览、群聊、权限、菜单、模板、设置等原型已规定菜单
-- 3) 补齐项目群聊/文件/文档权限，避免项目内功能因权限码缺失永久 403

-- ---------- 团队身份：VIEWER 降级为 MEMBER ----------
INSERT IGNORE INTO tenant_member_role (tenant_id, member_id, role_id, create_time)
SELECT mr.tenant_id,
       mr.member_id,
       (SELECT r2.id FROM tenant_role r2 WHERE r2.tenant_id = mr.tenant_id AND r2.role_code = 'TENANT_MEMBER' LIMIT 1),
       NOW()
FROM tenant_member_role mr
         INNER JOIN tenant_role r ON r.id = mr.role_id
WHERE r.role_code = 'TENANT_VIEWER';

DELETE mr FROM tenant_member_role mr
    INNER JOIN tenant_role r ON r.id = mr.role_id
WHERE r.role_code = 'TENANT_VIEWER';

UPDATE tenant_member
SET team_role = 'MEMBER',
    update_time = NOW()
WHERE team_role = 'VIEWER';

UPDATE tenant_role
SET status = 0,
    is_deleted = 1,
    remark = 'V1.3 起团队仅保留 OWNER / ADMIN / MEMBER，观察员改为项目角色',
    update_time = NOW()
WHERE role_code = 'TENANT_VIEWER';

-- ---------- 团队菜单：补齐原型页面 ----------
UPDATE tenant_menu
SET menu_name = '角色权限', route_path = '/settings/roles', visible = 1, sort_no = 50
WHERE tenant_id = 1 AND menu_code = 'team:roles';

UPDATE tenant_menu
SET menu_name = '菜单配置', route_path = '/settings/menus', visible = 1, sort_no = 60
WHERE tenant_id = 1 AND menu_code = 'team:menus';

UPDATE tenant_menu
SET menu_name = '项目模板', route_path = '/team/templates', visible = 1, sort_no = 95
WHERE tenant_id = 1 AND menu_code = 'team:templates';

UPDATE tenant_menu
SET menu_name = '团队设置', route_path = '/team/settings', visible = 1, sort_no = 120
WHERE tenant_id = 1 AND menu_code = 'team:settings';

INSERT INTO tenant_menu (id, tenant_id, menu_code, parent_id, menu_name, route_path, perm_code, sort_no, visible, default_visible, create_time, update_time)
VALUES (18, 1, 'team:overview', 0, '团队概览', '/team/overview', 'team:workbench:view', 15, 1, 1, NOW(), NOW()),
       (19, 1, 'team:chat', 0, '团队群聊', '/chat', 'team:project:view', 75, 1, 1, NOW(), NOW()),
       (20, 1, 'team:permissions', 0, '权限目录', '/settings/permissions', 'team:role:view', 55, 1, 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), route_path = VALUES(route_path), visible = VALUES(visible);

-- 组长：全部团队菜单
INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible, create_time)
SELECT 1, r.id, m.id, 1, NOW()
FROM tenant_role r
         CROSS JOIN tenant_menu m
WHERE r.tenant_id = 1
  AND r.role_code = 'TENANT_OWNER'
  AND m.tenant_id = 1;

-- 团队管理员：除菜单配置外全部可见
INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible, create_time)
SELECT 1, r.id, m.id, 1, NOW()
FROM tenant_role r
         CROSS JOIN tenant_menu m
WHERE r.tenant_id = 1
  AND r.role_code = 'TENANT_ADMIN'
  AND m.tenant_id = 1
  AND m.menu_code <> 'team:menus';

-- 团队成员：工作台/概览/项目/模板/任务/计划/群聊/成员/通知/工单
INSERT IGNORE INTO tenant_role_menu (tenant_id, role_id, menu_id, visible, create_time)
SELECT 1, r.id, m.id, 1, NOW()
FROM tenant_role r
         CROSS JOIN tenant_menu m
WHERE r.tenant_id = 1
  AND r.role_code = 'TENANT_MEMBER'
  AND m.menu_code IN ('team:workbench', 'team:overview', 'team:projects', 'team:templates',
                      'team:tasks', 'team:plans', 'team:chat', 'team:members',
                      'team:notifications', 'team:support');

-- ---------- 补齐团队成员权限：群聊发言 ----------
INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status, create_time, update_time)
VALUES ('team:chat:send', '团队群聊发言', 'TENANT', 'BUTTON', 'chat', 1, NOW(), NOW()),
       ('team:chat:manage', '群公告与消息管理', 'TENANT', 'BUTTON', 'chat', 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name), status = 1;

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code, create_time)
SELECT 1, r.id, p.perm_code, NOW()
FROM tenant_role r
         CROSS JOIN permission p
WHERE r.tenant_id = 1
  AND r.role_code IN ('TENANT_OWNER', 'TENANT_ADMIN', 'TENANT_MEMBER')
  AND p.perm_code = 'team:chat:send';

INSERT IGNORE INTO tenant_role_permission (tenant_id, role_id, perm_code, create_time)
SELECT 1, r.id, p.perm_code, NOW()
FROM tenant_role r
         CROSS JOIN permission p
WHERE r.tenant_id = 1
  AND r.role_code IN ('TENANT_OWNER', 'TENANT_ADMIN')
  AND p.perm_code = 'team:chat:manage';

-- ---------- 项目权限：群聊/文件/文档 ----------
INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status, create_time, update_time)
VALUES ('project:chat:view', '项目群查看', 'PROJECT', 'MENU', 'collab', 1, NOW(), NOW()),
       ('project:chat:send', '项目群发言', 'PROJECT', 'BUTTON', 'collab', 1, NOW(), NOW()),
       ('project:chat:manage', '项目群管理', 'PROJECT', 'BUTTON', 'collab', 1, NOW(), NOW()),
       ('project:file:view', '项目文件查看', 'PROJECT', 'MENU', 'collab', 1, NOW(), NOW()),
       ('project:file:upload', '项目文件上传', 'PROJECT', 'BUTTON', 'collab', 1, NOW(), NOW()),
       ('project:doc:view', '协作文档查看', 'PROJECT', 'MENU', 'collab', 1, NOW(), NOW()),
       ('project:doc:edit', '协作文档编辑', 'PROJECT', 'BUTTON', 'collab', 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name), status = 1;

-- 项目三角色：所有角色可看群/文件/文档，负责人与成员可发言、上传、编辑
INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code, create_time)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code, NOW()
FROM project_role r
         CROSS JOIN permission p
WHERE r.is_deleted = 0
  AND p.perm_code IN ('project:chat:view', 'project:file:view', 'project:doc:view');

INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code, create_time)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code, NOW()
FROM project_role r
         CROSS JOIN permission p
WHERE r.is_deleted = 0
  AND r.role_code IN ('PROJECT_LEAD', 'PROJECT_MEMBER')
  AND p.perm_code IN ('project:chat:send', 'project:file:upload', 'project:doc:edit');

INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code, create_time)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code, NOW()
FROM project_role r
         CROSS JOIN permission p
WHERE r.is_deleted = 0
  AND r.role_code = 'PROJECT_LEAD'
  AND p.perm_code = 'project:chat:manage';
