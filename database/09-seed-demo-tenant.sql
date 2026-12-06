-- 09-seed-demo-tenant.sql
-- 演示租户：星舟软件科技有限公司（20 人）；另含 1 个试用租户、1 个过期租户
USE teamtask;
SET NAMES utf8mb4;

-- 租户
INSERT INTO tenant (id, code, name, contact_name, status, trial_start_at, trial_end_at, seat_limit, project_limit, storage_limit_mb, owner_user_id, remark)
VALUES
    (1, 'XZSOFT', '星舟软件科技有限公司', '林知远', 'ACTIVE',
     DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 23 DAY), 25, 30, 51200, 1, '演示租户：软件公司，20 人'),
    (2, 'YUNFAN', '云帆工程咨询有限公司', '周予安', 'TRIAL',
     DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 4 DAY), 5, 3, 1024, 21, '试用租户：7 天试用中'),
    (3, 'LINGXIU', '灵秀设计工作室', '苏晚', 'EXPIRED',
     DATE_SUB(NOW(), INTERVAL 40 DAY), DATE_SUB(NOW(), INTERVAL 33 DAY), 5, 3, 1024, 22, '过期租户：试用已结束')
ON DUPLICATE KEY UPDATE name = VALUES(name), status = VALUES(status);

-- 演示公司成员：统一密码 123456
INSERT INTO tenant_user (id, tenant_id, username, password_hash, nickname, role, department_id, position_id, status)
VALUES
    (1,  1, 'owner',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '林知远', 'OWNER',  1, 1, 1),
    (2,  1, 'pm01',   '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '顾棠',   'ADMIN',  2, 2, 1),
    (3,  1, 'hr01',   '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '沈清',   'ADMIN',  7, 9, 1),
    (4,  1, 'pm02',   '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '周砚',   'MEMBER', 2, 2, 1),
    (5,  1, 'dev01',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '陈默',   'MEMBER', 3, 5, 1),
    (6,  1, 'dev02',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '许星河', 'MEMBER', 3, 4, 1),
    (7,  1, 'dev03',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '江屿',   'MEMBER', 3, 5, 1),
    (8,  1, 'dev04',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '林一',   'MEMBER', 3, 4, 1),
    (9,  1, 'dev05',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '唐可可', 'MEMBER', 3, 5, 1),
    (10, 1, 'test01', '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '苏禾',   'MEMBER', 4, 6, 1),
    (11, 1, 'test02', '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '何夕',   'MEMBER', 4, 6, 1),
    (12, 1, 'imp01',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '罗启',   'MEMBER', 5, 7, 1),
    (13, 1, 'imp02',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '叶青',   'MEMBER', 5, 7, 1),
    (14, 1, 'mk01',   '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '白露',   'MEMBER', 6, 8, 1),
    (15, 1, 'mk02',   '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '程野',   'MEMBER', 6, 8, 1),
    (16, 1, 'ops01',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '夏知',   'MEMBER', 1, 3, 1),
    (17, 1, 'dev06',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '温言',   'MEMBER', 3, 5, 1),
    (18, 1, 'dev07',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '陆离',   'MEMBER', 3, 4, 1),
    (19, 1, 'test03', '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '宋雨',   'MEMBER', 4, 6, 1),
    (20, 1, 'imp03',  '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '方舟',   'MEMBER', 5, 7, 1),
    (21, 2, 'yunfan', '$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '周予安', 'OWNER',  NULL, NULL, 1),
    (22, 3, 'lingxiu','$2b$10$7KH9PgsWuo9giSuBfjqf7uyJmLTQtjgpFcGcTn6C7hKnatiqonnIW', '苏晚',   'OWNER',  NULL, NULL, 1)
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname), role = VALUES(role), status = VALUES(status);

-- 部门
INSERT INTO department (id, tenant_id, name, parent_id, sort)
VALUES
    (1, 1, '总经办', NULL, 1),
    (2, 1, '产品部', NULL, 2),
    (3, 1, '研发部', NULL, 3),
    (4, 1, '测试部', NULL, 4),
    (5, 1, '实施部', NULL, 5),
    (6, 1, '市场部', NULL, 6),
    (7, 1, '人事行政部', NULL, 7)
ON DUPLICATE KEY UPDATE name = VALUES(name), sort = VALUES(sort);

-- 岗位
INSERT INTO position (id, tenant_id, name, sort)
VALUES
    (1, 1, '总经理', 1),
    (2, 1, '产品经理', 2),
    (3, 1, '项目经理', 3),
    (4, 1, '前端工程师', 4),
    (5, 1, '后端工程师', 5),
    (6, 1, '测试工程师', 6),
    (7, 1, '实施顾问', 7),
    (8, 1, '市场专员', 8),
    (9, 1, 'HR', 9)
ON DUPLICATE KEY UPDATE name = VALUES(name), sort = VALUES(sort);

-- 字典
INSERT INTO dict_type (id, tenant_id, code, name, system_flag)
VALUES
    (1, 1, 'PROJECT_TYPE', '项目类型', 1),
    (2, 1, 'TASK_PRIORITY', '任务优先级', 1),
    (3, 1, 'PROJECT_ROLE', '项目角色', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO dict_item (id, tenant_id, type_id, label, value, sort, status)
VALUES
    (1, 1, 1, '软件项目', 'SOFTWARE', 1, 1),
    (2, 1, 1, '工程项目', 'ENGINEERING', 2, 1),
    (3, 1, 1, '市场活动', 'MARKETING', 3, 1),
    (4, 1, 1, '内部管理', 'INTERNAL', 4, 1),
    (5, 1, 2, '高', 'HIGH', 1, 1),
    (6, 1, 2, '中', 'MEDIUM', 2, 1),
    (7, 1, 2, '低', 'LOW', 3, 1),
    (8, 1, 3, '项目经理', 'PM', 1, 1),
    (9, 1, 3, '产品经理', 'PO', 2, 1),
    (10, 1, 3, '开发', 'DEV', 3, 1),
    (11, 1, 3, '测试', 'QA', 4, 1),
    (12, 1, 3, '实施', 'IMP', 5, 1)
ON DUPLICATE KEY UPDATE label = VALUES(label), value = VALUES(value), sort = VALUES(sort);

-- 订单与订阅：星舟软件已开通 Business 年付
INSERT INTO tenant_order (id, order_no, tenant_id, package_id, package_name, billing_cycle, amount, status, paid_at, activated_at, remark)
VALUES (1, 'SO202612010001', 1, 4, 'Business', 'YEAR', 2999.00, 'ACTIVE', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), '演示订单：年付')
ON DUPLICATE KEY UPDATE status = VALUES(status), paid_at = VALUES(paid_at), activated_at = VALUES(activated_at);

INSERT INTO tenant_subscription (id, tenant_id, package_id, order_id, status, start_at, end_at, seat_limit, project_limit)
VALUES
    (1, 1, 4, 1, 'ACTIVE', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 360 DAY), 25, 30),
    (2, 2, 1, NULL, 'TRIAL', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 4 DAY), 5, 3),
    (3, 3, 1, NULL, 'EXPIRED', DATE_SUB(NOW(), INTERVAL 40 DAY), DATE_SUB(NOW(), INTERVAL 33 DAY), 5, 3)
ON DUPLICATE KEY UPDATE status = VALUES(status), end_at = VALUES(end_at);

INSERT INTO payment_record (id, order_id, order_no, tenant_id, channel, amount, transaction_no, status, paid_at, raw_payload)
VALUES (1, 1, 'SO202612010001', 1, 'MOCK', 2999.00, 'MOCK-20261201-0001', 'SUCCESS', DATE_SUB(NOW(), INTERVAL 5 DAY), '{"channel":"MOCK","result":"SUCCESS"}')
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- 全员群
INSERT INTO chat_channel (id, tenant_id, project_id, type, name)
VALUES (1, 1, NULL, 'TENANT', '星舟软件全员群'),
       (7, 2, NULL, 'TENANT', '云帆咨询全员群'),
       (8, 3, NULL, 'TENANT', '灵秀设计全员群')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO chat_channel_member (id, tenant_id, channel_id, user_id, last_read_at)
SELECT id, 1, 1, id, NOW() FROM tenant_user WHERE tenant_id = 1
ON DUPLICATE KEY UPDATE last_read_at = VALUES(last_read_at);

INSERT INTO chat_channel_member (id, tenant_id, channel_id, user_id, last_read_at)
VALUES (100, 2, 7, 21, NOW()), (101, 3, 8, 22, NOW())
ON DUPLICATE KEY UPDATE last_read_at = VALUES(last_read_at);
