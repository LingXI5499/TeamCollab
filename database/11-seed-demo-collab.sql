-- 11-seed-demo-collab.sql
-- 演示群聊、资料库、过程总结、通知
USE teamtask;
SET NAMES utf8mb4;

-- 项目群
INSERT INTO chat_channel (id, tenant_id, project_id, type, name)
VALUES
    (2, 1, 1, 'PROJECT', '企业协同办公平台项目群'),
    (3, 1, 2, 'PROJECT', '客户关系管理系统项目群'),
    (4, 1, 3, 'PROJECT', '移动巡检 App 项目群'),
    (5, 1, 4, 'PROJECT', '数据中台一期项目群'),
    (6, 1, 5, 'PROJECT', '官网改版项目群')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 项目成员自动进入项目群
INSERT INTO chat_channel_member (tenant_id, channel_id, user_id, last_read_at)
SELECT 1, p.chat_channel_id, pm.user_id, NOW()
FROM project_member pm
         JOIN project p ON p.id = pm.project_id
WHERE p.tenant_id = 1
ON DUPLICATE KEY UPDATE last_read_at = VALUES(last_read_at);

-- 租户所有者（BOSS）可查看全部项目群
INSERT INTO chat_channel_member (tenant_id, channel_id, user_id, last_read_at)
SELECT 1, p.chat_channel_id, 1, NOW()
FROM project p
WHERE p.tenant_id = 1 AND p.chat_channel_id IS NOT NULL
ON DUPLICATE KEY UPDATE last_read_at = VALUES(last_read_at);

-- 资料目录
INSERT INTO project_folder (id, tenant_id, project_id, parent_id, name, created_by)
VALUES
    (1, 1, 1, NULL, '项目资料', 1),
    (2, 1, 1, 1, '需求文档', 2),
    (3, 1, 1, 1, '设计稿', 6),
    (4, 1, 2, NULL, '项目资料', 2),
    (5, 1, 2, 4, '需求与方案', 4),
    (6, 1, 2, 4, '测试用例', 11),
    (7, 1, 3, NULL, '项目资料', 4),
    (8, 1, 3, 7, '现场调研', 16),
    (9, 1, 3, 7, '原型', 16),
    (10, 1, 4, NULL, '项目资料', 5),
    (11, 1, 4, 10, '数据模型', 7),
    (12, 1, 4, 10, '验收材料', 16),
    (13, 1, 5, NULL, '项目资料', 14),
    (14, 1, 5, 13, '设计稿', 18),
    (15, 1, 5, 13, '上线材料', 14)
ON DUPLICATE KEY UPDATE name = VALUES(name), parent_id = VALUES(parent_id);

-- 资料文件（启动时 DemoDataInitializer 会在 storage/demo 下生成对应文件）
INSERT INTO project_file (id, tenant_id, project_id, folder_id, name, path, size, mime_type, uploader_id)
VALUES
    (1, 1, 1, 2, '需求规格说明书.md', 'demo/oa/requirements.md', 2048, 'text/markdown', 2),
    (2, 1, 1, 2, '系统架构说明.md', 'demo/oa/architecture.md', 1800, 'text/markdown', 5),
    (3, 1, 1, 3, '界面设计规范.md', 'demo/oa/design-spec.md', 1600, 'text/markdown', 6),
    (4, 1, 2, 5, 'CRM 需求说明.md', 'demo/crm/requirements.md', 1900, 'text/markdown', 4),
    (5, 1, 2, 6, '首期测试用例.md', 'demo/crm/test-cases.md', 2200, 'text/markdown', 11),
    (6, 1, 3, 8, '现场调研纪要.md', 'demo/inspect/research.md', 1500, 'text/markdown', 16),
    (7, 1, 3, 9, '移动端原型说明.md', 'demo/inspect/prototype.md', 1700, 'text/markdown', 16),
    (8, 1, 4, 11, '数据模型设计.md', 'demo/data/model.md', 2100, 'text/markdown', 7),
    (9, 1, 4, 12, 'UAT 验收记录.md', 'demo/data/uat.md', 1400, 'text/markdown', 16),
    (10, 1, 5, 14, '官网设计说明.md', 'demo/web/design.md', 1300, 'text/markdown', 18),
    (11, 1, 5, 15, '上线发布记录.md', 'demo/web/release.md', 1200, 'text/markdown', 14)
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), folder_id = VALUES(folder_id);

-- 过程性资料总结
INSERT INTO project_summary (id, tenant_id, project_id, title, content, author_id)
VALUES
    (1, 1, 1, '11 月迭代复盘',
     '本月完成组织架构、成员邀请、项目创建与任务看板的主体开发；当前登录权限、群聊与资料库进入联调阶段。风险是逾期任务集中在测试侧，需要增加测试资源。下月重点是统计看板与试点客户培训。', 1),
    (2, 1, 1, '需求评审结论',
     '需求评审确认 V1 范围包含租户隔离、项目自动群聊、资料库、任务状态机与五种看板视图；暂不做甘特图与自定义工作流。', 2),
    (3, 1, 2, '首期客户试点总结',
     '试点客户反馈客户查询与跟进记录最常用，商机漏斗看板对销售管理帮助明显。二期计划补充合同回款与移动端离线能力。', 2),
    (4, 1, 3, '现场调研纪要',
     '现场巡检存在弱网与照片上传失败问题，下一阶段重点验证离线缓存、断点续传与照片压缩方案。', 4),
    (5, 1, 4, '数据中台一期项目总结',
     '一期完成数据源接入、指标口径统一与报表服务上线，业务方 UAT 验收通过。后续需要持续治理数据质量与主数据。', 5),
    (6, 1, 5, '官网改版复盘',
     '官网改版按期上线，移动端访问占比提升。内容维护已迁移到内容管理系统，后续按季度更新案例与招聘信息。', 14)
ON DUPLICATE KEY UPDATE title = VALUES(title), content = VALUES(content);

-- 群聊消息
INSERT INTO chat_message (id, tenant_id, channel_id, sender_id, content, msg_type, created_at)
VALUES
    (1, 1, 1, 1, '大家好，本周五下午 4 点开全员周会。', 'TEXT', DATE_SUB(NOW(), INTERVAL 3 DAY)),
    (2, 1, 1, 2, '产品部会同步 OA 与 CRM 两个项目的进度。', 'TEXT', DATE_SUB(NOW(), INTERVAL 3 DAY)),
    (3, 1, 1, 3, '人事这边提醒大家周五前提交本月工时。', 'TEXT', DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (4, 1, 1, 5, '研发部本周集中处理登录权限与群聊联调。', 'TEXT', DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (5, 1, 1, 10, '测试用例已经更新到项目资料库，大家可以先看。', 'TEXT', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (6, 1, 2, 1, 'OA 项目今天重点把群聊 WebSocket 跑通。', 'TEXT', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (7, 1, 2, 5, '登录模块接口已经联调通过，下午发测试环境。', 'TEXT', DATE_SUB(NOW(), INTERVAL 20 HOUR)),
    (8, 1, 2, 6, '资料库上传下载页面今天可以提交第一版。', 'TEXT', DATE_SUB(NOW(), INTERVAL 18 HOUR)),
    (9, 1, 2, 10, '收到，我按登录、权限、群聊三条线补测试用例。', 'TEXT', DATE_SUB(NOW(), INTERVAL 16 HOUR)),
    (10, 1, 2, 2, '任务状态机的逾期规则再确认一下：到期未完成自动标记逾期。', 'TEXT', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
    (11, 1, 2, 1, '对，逾期后仍然可以启动或直接完成。', 'TEXT', DATE_SUB(NOW(), INTERVAL 10 HOUR)),
    (12, 1, 3, 2, 'CRM 客户跟进记录今天提测。', 'TEXT', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (13, 1, 3, 8, '跟进记录和下次联系提醒已经开发完，等接口联调。', 'TEXT', DATE_SUB(NOW(), INTERVAL 8 HOUR)),
    (14, 1, 3, 11, '商机模块还有 3 个用例没过，我整理到测试用例文档里了。', 'TEXT', DATE_SUB(NOW(), INTERVAL 6 HOUR)),
    (15, 1, 3, 2, '好，今天下午一起过一下。', 'TEXT', DATE_SUB(NOW(), INTERVAL 5 HOUR)),
    (16, 1, 4, 4, '巡检 App 的原型今天评审，重点看离线缓存方案。', 'TEXT', DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (17, 1, 4, 16, '原型已经发到项目资料库，大家评审前先看一下。', 'TEXT', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (18, 1, 4, 7, '点位模型我建议按路线、点位、巡检项三层拆。', 'TEXT', DATE_SUB(NOW(), INTERVAL 4 HOUR)),
    (19, 1, 5, 5, '数据中台一期已经完成归档，感谢大家。', 'TEXT', DATE_SUB(NOW(), INTERVAL 20 DAY)),
    (20, 1, 5, 16, '验收材料已经放到资料库，后续有问题随时找我。', 'TEXT', DATE_SUB(NOW(), INTERVAL 19 DAY)),
    (21, 1, 5, 12, '运维交接文档也归档了。', 'TEXT', DATE_SUB(NOW(), INTERVAL 18 DAY)),
    (22, 1, 6, 14, '官网改版项目已归档，后续内容更新走 CMS。', 'TEXT', DATE_SUB(NOW(), INTERVAL 60 DAY)),
    (23, 1, 6, 15, '好的，旧站内容已经全部迁移完成。', 'TEXT', DATE_SUB(NOW(), INTERVAL 59 DAY))
ON DUPLICATE KEY UPDATE content = VALUES(content);

-- 站内通知
INSERT INTO notification (id, tenant_id, user_id, type, title, content, biz_type, biz_id, is_read, created_at)
VALUES
    (1, 1, 5, 'TASK', '新任务指派', '你被指派了任务「登录与权限模块开发」，截止日期为 2 天后。', 'TASK', 5, 0, DATE_SUB(NOW(), INTERVAL 2 HOUR)),
    (2, 1, 10, 'TASK', '任务已逾期', '任务「任务状态机测试」已超过截止日期，请尽快处理。', 'TASK', 16, 0, DATE_SUB(NOW(), INTERVAL 4 HOUR)),
    (3, 1, 1, 'TASK', '上线验收提醒', '任务「上线验收」已经逾期，请确认验收安排。', 'TASK', 21, 0, DATE_SUB(NOW(), INTERVAL 6 HOUR)),
    (4, 1, 2, 'CHAT', '项目群有新消息', '企业协同办公平台项目群有 3 条新消息。', 'CHANNEL', 2, 1, DATE_SUB(NOW(), INTERVAL 8 HOUR)),
    (5, 1, 6, 'FILE', '资料库新增文件', '「需求规格说明书.md」已上传到企业协同办公平台资料库。', 'PROJECT', 1, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (6, 1, 12, 'TASK', '培训安排', '试点客户培训已安排在 5 天后，请准备培训材料。', 'TASK', 20, 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (7, 1, 4, 'PROJECT', '立项评审提醒', '移动巡检 App 立项评审已逾期，请尽快推进。', 'TASK', 54, 0, DATE_SUB(NOW(), INTERVAL 3 HOUR))
ON DUPLICATE KEY UPDATE title = VALUES(title), content = VALUES(content), is_read = VALUES(is_read);
