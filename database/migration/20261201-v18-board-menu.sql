-- 任务入口对齐原型：/tasks 改为项目任务看板，我的任务收进 /tasks/mine
UPDATE tenant_menu
SET menu_name = '任务看板', update_time = NOW()
WHERE route_path = '/tasks';
