-- 12-verify-tenant-isolation.sql
-- 跨租户隔离校验：所有结果应为 0 或 PASS
USE teamtask;
SET NAMES utf8mb4;

SELECT 'tenant_user 租户不一致' AS check_item, COUNT(*) AS bad_rows
FROM tenant_user tu LEFT JOIN tenant t ON t.id = tu.tenant_id
WHERE t.id IS NULL;

SELECT 'project 租户不一致' AS check_item, COUNT(*) AS bad_rows
FROM project p JOIN project_member pm ON pm.project_id = p.id
WHERE pm.tenant_id <> p.tenant_id;

SELECT 'task 与项目租户不一致' AS check_item, COUNT(*) AS bad_rows
FROM task t JOIN project p ON p.id = t.project_id
WHERE t.tenant_id <> p.tenant_id;

SELECT 'task 负责人跨租户' AS check_item, COUNT(*) AS bad_rows
FROM task t JOIN tenant_user u ON u.id = t.assignee_id
WHERE u.tenant_id <> t.tenant_id;

SELECT '项目成员跨租户' AS check_item, COUNT(*) AS bad_rows
FROM project_member pm JOIN tenant_user u ON u.id = pm.user_id
WHERE u.tenant_id <> pm.tenant_id;

SELECT '群聊成员跨租户' AS check_item, COUNT(*) AS bad_rows
FROM chat_channel_member cm JOIN tenant_user u ON u.id = cm.user_id
WHERE u.tenant_id <> cm.tenant_id;

SELECT '任务评论跨租户' AS check_item, COUNT(*) AS bad_rows
FROM task_comment c JOIN tenant_user u ON u.id = c.user_id
WHERE u.tenant_id <> c.tenant_id;

SELECT '通知接收人跨租户' AS check_item, COUNT(*) AS bad_rows
FROM notification n JOIN tenant_user u ON u.id = n.user_id
WHERE u.tenant_id <> n.tenant_id;

SELECT '隔离校验结论' AS check_item,
       CASE WHEN (
           SELECT COUNT(*) FROM project p JOIN project_member pm ON pm.project_id = p.id WHERE pm.tenant_id <> p.tenant_id
       ) = 0 THEN 'PASS' ELSE 'FAIL' END AS result;
