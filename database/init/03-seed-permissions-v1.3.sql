-- ============================================================
-- TeamCollab V1.3 权限目录种子
-- 依赖：database/migration/V1.3__business_loop.sql
-- 说明：全量目录 86 条；platform_permission 为兼容旧表同步平台 36 条。
-- ============================================================
SET NAMES utf8mb4;

INSERT INTO permission (perm_code, perm_name, scope, perm_type, perm_group, status) VALUES
('platform:dashboard:view', '平台看板查看', 'PLATFORM', 'MENU', 'dashboard', 1),
('platform:tenant:list', '租户列表/详情', 'PLATFORM', 'MENU', 'tenant', 1),
('platform:tenant:create', '开通租户', 'PLATFORM', 'BUTTON', 'tenant', 1),
('platform:tenant:update', '修改租户元数据/套餐', 'PLATFORM', 'BUTTON', 'tenant', 1),
('platform:tenant:suspend', '停用/恢复租户', 'PLATFORM', 'BUTTON', 'tenant', 1),
('platform:onboarding:manage', '开通与初始化管理', 'PLATFORM', 'BUTTON', 'tenant', 1),
('platform:onboarding:approve', '审批自助开通申请', 'PLATFORM', 'BUTTON', 'tenant', 1),
('platform:template:list', '项目模板查看', 'PLATFORM', 'MENU', 'template', 1),
('platform:template:manage', '项目模板编辑', 'PLATFORM', 'BUTTON', 'template', 1),
('platform:template:publish', '项目模板发布/下架', 'PLATFORM', 'BUTTON', 'template', 1),
('platform:plan:list', '套餐查看', 'PLATFORM', 'MENU', 'billing', 1),
('platform:plan:manage', '套餐/价格/权益编辑', 'PLATFORM', 'BUTTON', 'billing', 1),
('platform:coupon:manage', '优惠券管理', 'PLATFORM', 'BUTTON', 'billing', 1),
('platform:order:view', '订单查看', 'PLATFORM', 'MENU', 'billing', 1),
('platform:order:manage', '订单操作（关单/补单）', 'PLATFORM', 'BUTTON', 'billing', 1),
('platform:refund:apply', '退款代申请', 'PLATFORM', 'BUTTON', 'refund', 1),
('platform:refund:review', '退款初审', 'PLATFORM', 'BUTTON', 'refund', 1),
('platform:refund:approve', '退款终审', 'PLATFORM', 'BUTTON', 'refund', 1),
('platform:invoice:apply', '发票申请受理', 'PLATFORM', 'BUTTON', 'invoice', 1),
('platform:invoice:issue', '发票开具/红冲', 'PLATFORM', 'BUTTON', 'invoice', 1),
('platform:finance:view', '经营分析查看', 'PLATFORM', 'MENU', 'finance', 1),
('platform:cost:manage', '成本录入/口径', 'PLATFORM', 'BUTTON', 'finance', 1),
('platform:role:manage', '平台角色管理', 'PLATFORM', 'BUTTON', 'rbac', 1),
('platform:permission:manage', '平台权限目录管理', 'PLATFORM', 'BUTTON', 'rbac', 1),
('platform:menu:manage', '平台菜单管理', 'PLATFORM', 'BUTTON', 'rbac', 1),
('platform:admin:manage', '平台账号/员工管理', 'PLATFORM', 'BUTTON', 'rbac', 1),
('platform:audit:view', '平台审计查看', 'PLATFORM', 'MENU', 'audit', 1),
('platform:audit:export', '审计导出', 'PLATFORM', 'BUTTON', 'audit', 1),
('platform:oplog:view', '操作日志查看', 'PLATFORM', 'MENU', 'audit', 1),
('platform:support:ticket:manage', '工单处理', 'PLATFORM', 'BUTTON', 'support', 1),
('platform:support:broadcast', '公告触达', 'PLATFORM', 'BUTTON', 'support', 1),
('platform:support:kb:manage', '知识库维护', 'PLATFORM', 'BUTTON', 'support', 1),
('platform:support:grant:request', '只读授权申请', 'PLATFORM', 'BUTTON', 'support', 1),
('platform:subscription:view', '订阅/权益查看', 'PLATFORM', 'MENU', 'billing', 1),
('platform:subscription:manage', '订阅/权益调整', 'PLATFORM', 'BUTTON', 'billing', 1),
('platform:tenant:export', '租户数据导出', 'PLATFORM', 'BUTTON', 'tenant', 1),
('team:workbench:view', '团队工作台查看', 'TENANT', 'MENU', 'workbench', 1),
('team:project:view', '团队项目列表查看', 'TENANT', 'MENU', 'project', 1),
('team:project:create', '创建项目（直建）', 'TENANT', 'BUTTON', 'project', 1),
('team:project:apply', '发起项目申请', 'TENANT', 'BUTTON', 'project', 1),
('team:member:view', '成员列表查看', 'TENANT', 'MENU', 'member', 1),
('team:member:invite', '邀请成员', 'TENANT', 'BUTTON', 'member', 1),
('team:member:remove', '移除成员', 'TENANT', 'BUTTON', 'member', 1),
('team:member:role:assign', '分配团队身份', 'TENANT', 'BUTTON', 'member', 1),
('team:role:manage', '团队角色管理', 'TENANT', 'BUTTON', 'rbac', 1),
('team:role_template:manage', '租户角色模板库', 'TENANT', 'BUTTON', 'rbac', 1),
('team:menu:manage', '团队菜单可见性', 'TENANT', 'BUTTON', 'rbac', 1),
('team:settings:edit', '团队设置编辑', 'TENANT', 'BUTTON', 'settings', 1),
('team:billing:view', '套餐与账单查看', 'TENANT', 'MENU', 'billing', 1),
('team:billing:pay', '支付/续费/增购', 'TENANT', 'BUTTON', 'billing', 1),
('team:audit:view', '团队审计查看', 'TENANT', 'MENU', 'audit', 1),
('team:notification:view', '通知中心查看', 'TENANT', 'MENU', 'notification', 1),
('team:chat:send', '团队群聊发言', 'TENANT', 'BUTTON', 'chat', 1),
('team:chat:manage', '群公告/禁言/删消息', 'TENANT', 'BUTTON', 'chat', 1),
('team:export:data', '团队数据导出', 'TENANT', 'BUTTON', 'export', 1),
('team:owner:transfer', '转让 OWNER', 'TENANT', 'BUTTON', 'owner', 1),
('team:team:dissolve', '解散团队', 'TENANT', 'BUTTON', 'owner', 1),
('team:usage:view', '用量/配额查看', 'TENANT', 'MENU', 'billing', 1),
('project:view', '项目概览查看', 'PROJECT', 'MENU', 'project', 1),
('project:edit', '编辑项目', 'PROJECT', 'BUTTON', 'project', 1),
('project:archive', '结项/归档', 'PROJECT', 'BUTTON', 'project', 1),
('project:member:view', '项目成员查看', 'PROJECT', 'MENU', 'member', 1),
('project:member:manage', '项目成员管理', 'PROJECT', 'BUTTON', 'member', 1),
('project:phase:manage', '阶段增删/排序/门禁', 'PROJECT', 'BUTTON', 'phase', 1),
('project:phase:accept', '阶段验收', 'PROJECT', 'BUTTON', 'phase', 1),
('project:task:create', '创建任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:assign', '指派负责人', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:edit', '编辑任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:delete', '删除任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:submit', '提交完成', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:verify', '验收任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:return', '退回任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:reopen', '重开任务', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:delay:apply', '申请延期', 'PROJECT', 'BUTTON', 'task', 1),
('project:task:delay:approve', '审批延期', 'PROJECT', 'BUTTON', 'task', 1),
('project:plan:view', '周/日计划查看', 'PROJECT', 'MENU', 'plan', 1),
('project:plan:week:manage', '周计划排期/发布', 'PROJECT', 'BUTTON', 'plan', 1),
('project:plan:daily:write', '日计划/工时填写', 'PROJECT', 'BUTTON', 'plan', 1),
('project:plan:report:submit', '日报提交', 'PROJECT', 'BUTTON', 'plan', 1),
('project:comment:create', '评论/@', 'PROJECT', 'BUTTON', 'collab', 1),
('project:file:upload', '附件上传', 'PROJECT', 'BUTTON', 'collab', 1),
('project:chat:send', '项目群发言', 'PROJECT', 'BUTTON', 'collab', 1),
('project:role:manage', '项目角色配置', 'PROJECT', 'BUTTON', 'rbac', 1),
('project:menu:manage', '项目菜单可见性', 'PROJECT', 'BUTTON', 'rbac', 1),
('project:audit:view', '项目审计查看', 'PROJECT', 'MENU', 'audit', 1),
('project:export', '项目数据导出', 'PROJECT', 'BUTTON', 'export', 1)
ON DUPLICATE KEY UPDATE perm_name=VALUES(perm_name), scope=VALUES(scope), perm_type=VALUES(perm_type), perm_group=VALUES(perm_group), status=1;

-- 兼容旧表：platform_permission
INSERT INTO platform_permission (perm_code, perm_name, perm_type, parent_id) VALUES
('platform:dashboard:view', '平台看板查看', 'MENU', 0),
('platform:tenant:list', '租户列表/详情', 'MENU', 0),
('platform:tenant:create', '开通租户', 'BUTTON', 0),
('platform:tenant:update', '修改租户元数据/套餐', 'BUTTON', 0),
('platform:tenant:suspend', '停用/恢复租户', 'BUTTON', 0),
('platform:onboarding:manage', '开通与初始化管理', 'BUTTON', 0),
('platform:onboarding:approve', '审批自助开通申请', 'BUTTON', 0),
('platform:template:list', '项目模板查看', 'MENU', 0),
('platform:template:manage', '项目模板编辑', 'BUTTON', 0),
('platform:template:publish', '项目模板发布/下架', 'BUTTON', 0),
('platform:plan:list', '套餐查看', 'MENU', 0),
('platform:plan:manage', '套餐/价格/权益编辑', 'BUTTON', 0),
('platform:coupon:manage', '优惠券管理', 'BUTTON', 0),
('platform:order:view', '订单查看', 'MENU', 0),
('platform:order:manage', '订单操作（关单/补单）', 'BUTTON', 0),
('platform:refund:apply', '退款代申请', 'BUTTON', 0),
('platform:refund:review', '退款初审', 'BUTTON', 0),
('platform:refund:approve', '退款终审', 'BUTTON', 0),
('platform:invoice:apply', '发票申请受理', 'BUTTON', 0),
('platform:invoice:issue', '发票开具/红冲', 'BUTTON', 0),
('platform:finance:view', '经营分析查看', 'MENU', 0),
('platform:cost:manage', '成本录入/口径', 'BUTTON', 0),
('platform:role:manage', '平台角色管理', 'BUTTON', 0),
('platform:permission:manage', '平台权限目录管理', 'BUTTON', 0),
('platform:menu:manage', '平台菜单管理', 'BUTTON', 0),
('platform:admin:manage', '平台账号/员工管理', 'BUTTON', 0),
('platform:audit:view', '平台审计查看', 'MENU', 0),
('platform:audit:export', '审计导出', 'BUTTON', 0),
('platform:oplog:view', '操作日志查看', 'MENU', 0),
('platform:support:ticket:manage', '工单处理', 'BUTTON', 0),
('platform:support:broadcast', '公告触达', 'BUTTON', 0),
('platform:support:kb:manage', '知识库维护', 'BUTTON', 0),
('platform:support:grant:request', '只读授权申请', 'BUTTON', 0),
('platform:subscription:view', '订阅/权益查看', 'MENU', 0),
('platform:subscription:manage', '订阅/权益调整', 'BUTTON', 0),
('platform:tenant:export', '租户数据导出', 'BUTTON', 0)
ON DUPLICATE KEY UPDATE perm_name=VALUES(perm_name), perm_type=VALUES(perm_type);

-- PLATFORM_SUPER_ADMIN: 36 条
INSERT IGNORE INTO platform_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM platform_role r JOIN platform_permission p
WHERE r.role_code = 'PLATFORM_SUPER_ADMIN' AND p.perm_code IN ('platform:dashboard:view', 'platform:tenant:list', 'platform:tenant:create', 'platform:tenant:update', 'platform:tenant:suspend', 'platform:onboarding:manage', 'platform:onboarding:approve', 'platform:template:list', 'platform:template:manage', 'platform:template:publish', 'platform:plan:list', 'platform:plan:manage', 'platform:coupon:manage', 'platform:order:view', 'platform:order:manage', 'platform:refund:apply', 'platform:refund:review', 'platform:refund:approve', 'platform:invoice:apply', 'platform:invoice:issue', 'platform:finance:view', 'platform:cost:manage', 'platform:role:manage', 'platform:permission:manage', 'platform:menu:manage', 'platform:admin:manage', 'platform:audit:view', 'platform:audit:export', 'platform:oplog:view', 'platform:support:ticket:manage', 'platform:support:broadcast', 'platform:support:kb:manage', 'platform:support:grant:request', 'platform:subscription:view', 'platform:subscription:manage', 'platform:tenant:export');

-- PLATFORM_SUPPORT: 20 条
INSERT IGNORE INTO platform_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM platform_role r JOIN platform_permission p
WHERE r.role_code = 'PLATFORM_SUPPORT' AND p.perm_code IN ('platform:dashboard:view', 'platform:tenant:list', 'platform:tenant:create', 'platform:tenant:update', 'platform:onboarding:manage', 'platform:onboarding:approve', 'platform:template:list', 'platform:plan:list', 'platform:order:view', 'platform:refund:apply', 'platform:refund:review', 'platform:invoice:apply', 'platform:finance:view', 'platform:audit:view', 'platform:oplog:view', 'platform:support:ticket:manage', 'platform:support:broadcast', 'platform:support:kb:manage', 'platform:support:grant:request', 'platform:subscription:view');

-- 项目基础角色模板（3 个），权限来自 02-permission-catalog.csv 的默认授予
INSERT INTO role_template (role_code, role_name, version, scope, permissions_json, menus_json, data_scope, publish_status, description) VALUES
('PROJECT_LEAD', '项目负责人', 1, 'PROJECT', '["project:view", "project:edit", "project:archive", "project:member:view", "project:member:manage", "project:phase:manage", "project:phase:accept", "project:task:create", "project:task:assign", "project:task:edit", "project:task:delete", "project:task:submit", "project:task:verify", "project:task:return", "project:task:reopen", "project:task:delay:apply", "project:task:delay:approve", "project:plan:view", "project:plan:week:manage", "project:plan:daily:write", "project:plan:report:submit", "project:comment:create", "project:file:upload", "project:chat:send", "project:role:manage", "project:menu:manage", "project:audit:view", "project:export"]', '["project:view", "project:member:view", "project:plan:view", "project:task:create", "project:role:manage", "project:menu:manage"]', 'PROJECT', 'PUBLISHED', 'V1.3 基础模板'),
('PROJECT_MEMBER', '项目成员', 1, 'PROJECT', '["project:view", "project:member:view", "project:task:create", "project:task:assign", "project:task:edit", "project:task:submit", "project:task:delay:apply", "project:plan:view", "project:plan:daily:write", "project:plan:report:submit", "project:comment:create", "project:file:upload", "project:chat:send"]', '["project:view", "project:member:view", "project:plan:view"]', 'PROJECT', 'PUBLISHED', 'V1.3 基础模板'),
('PROJECT_VIEWER', '项目观察员', 1, 'PROJECT', '["project:view", "project:member:view", "project:plan:view"]', '["project:view", "project:member:view", "project:plan:view"]', 'PROJECT', 'PUBLISHED', 'V1.3 基础模板')
ON DUPLICATE KEY UPDATE role_name=VALUES(role_name), permissions_json=VALUES(permissions_json), menus_json=VALUES(menus_json), data_scope=VALUES(data_scope), publish_status=VALUES(publish_status), description=VALUES(description);
