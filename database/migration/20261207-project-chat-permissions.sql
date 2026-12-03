-- 补齐既有项目默认角色的群聊权限。使用角色和权限码的唯一键，支持重复执行。
START TRANSACTION;

INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status, remark)
VALUES ('project:chat:view', '项目群查看', 'PROJECT', 'MENU', 'collab', 1, '查看项目群和消息'),
       ('project:chat:send', '项目群发言', 'PROJECT', 'BUTTON', 'collab', 1, '在项目群发消息'),
       ('project:chat:manage', '项目群管理', 'PROJECT', 'BUTTON', 'collab', 1, '创建项目群频道')
ON DUPLICATE KEY UPDATE perm_code = permission.perm_code;

INSERT IGNORE INTO project_role_permission (tenant_id, project_id, role_id, perm_code)
SELECT r.tenant_id, r.project_id, r.id, p.perm_code
FROM project_role r
JOIN project pr ON pr.id = r.project_id AND pr.tenant_id = r.tenant_id AND pr.is_deleted = 0
JOIN permission p ON p.scope = 'PROJECT'
  AND (p.perm_code IN ('project:chat:view', 'project:chat:send')
       OR (r.role_code = 'PROJECT_LEAD' AND p.perm_code = 'project:chat:manage'))
WHERE r.role_code IN ('PROJECT_LEAD', 'PROJECT_MEMBER')
  AND r.role_type = 'BUILTIN'
  AND r.is_customized = 0
  AND r.status = 1
  AND r.is_deleted = 0;

COMMIT;
