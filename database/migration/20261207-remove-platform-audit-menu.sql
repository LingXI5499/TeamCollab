-- 下线平台「审计日志」菜单：与「操作日志」内容重复。
-- 只删菜单与角色绑定，保留 operation_log 表与 platform:audit:view 权限（操作日志仍在用）。
-- 幂等：可重复执行。

DELETE rm FROM platform_role_menu rm
    INNER JOIN platform_menu m ON m.id = rm.menu_id
WHERE m.menu_code = 'platform:audit-logs';

UPDATE platform_menu SET is_deleted = 1 WHERE menu_code = 'platform:audit-logs';
