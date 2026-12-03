-- ============================================================================
-- TeamCollab · 建表校验脚本
-- ----------------------------------------------------------------------------
-- 用途   验证 01-schema.sql 是否建对、03-seed.sql 是否灌全
-- 前提   已执行 01-schema.sql 与 03-seed.sql
-- 执行   mysql -u root -p teamcollab < database/02-verify.sql
-- 输出   一张 _check 结果表：section / item / expected / actual / result
--        末尾附 FAIL 明细与汇总；全部 PASS 时最后一行显示 ALL PASS
-- 说明   只读校验，除临时表外不写入任何数据；可重复执行
-- ============================================================================

SET NAMES utf8mb4;
USE teamcollab;

DROP TABLE IF EXISTS _check;
DROP TABLE IF EXISTS _exp_table;
DROP TABLE IF EXISTS _exp_col;
DROP TABLE IF EXISTS _exp_index;
DROP TABLE IF EXISTS _exp_normindex;
DROP TABLE IF EXISTS _exp_check;

CREATE TABLE _check (
    seq      int           NOT NULL AUTO_INCREMENT,
    section  varchar(24)   NOT NULL COMMENT '检查分区',
    item     varchar(160)  NOT NULL COMMENT '检查项',
    expected varchar(120)  NOT NULL COMMENT '期望',
    actual   varchar(120)  NOT NULL COMMENT '实际',
    result   varchar(8)    NOT NULL COMMENT 'PASS/FAIL',
    PRIMARY KEY (seq)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- 期望清单 1：65 张表，need_tenant=1 表示该表必须带 tenant_id 且有索引
-- ---------------------------------------------------------------------------
CREATE TABLE _exp_table (
    module      char(1)     NOT NULL,
    table_name  varchar(64) NOT NULL,
    need_tenant tinyint     NOT NULL DEFAULT 1,
    PRIMARY KEY (table_name)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

INSERT INTO _exp_table (module, table_name, need_tenant) VALUES
-- A 身份与账号 10
('A','sys_user',0),('A','platform_admin',0),('A','tenant',0),('A','tenant_member',1),
('A','tenant_invite',1),('A','tenant_apply',0),('A','login_log',0),
('A','user_session',0),('A','verification_code',0),('A','tenant_offboarding',1),
-- B 权限与 RBAC 13
('B','permission',0),('B','platform_role',0),('B','platform_menu',0),('B','platform_admin_role',0),
('B','platform_role_permission',0),('B','platform_role_menu',0),('B','tenant_role',1),
('B','tenant_menu',1),('B','tenant_member_role',1),('B','tenant_role_permission',1),
('B','tenant_role_menu',1),('B','role_template',0),('B','tenant_role_template',1),
-- C 项目与执行 23
('C','project_template',0),('C','project_template_role',0),('C','project',1),('C','project_apply',1),
('C','project_apply_member',1),
('C','project_member',1),('C','project_role',1),('C','project_menu',1),
('C','project_role_permission',1),('C','project_role_menu',1),('C','project_member_role',1),
('C','project_phase',1),('C','phase_acceptance',1),('C','task',1),('C','task_condition',1),
('C','task_collaborator',1),('C','task_comment',1),('C','task_event',1),
('C','task_delay_apply',1),('C','task_dependency',1),
('C','week_plan',1),('C','daily_plan',1),('C','plan_item',1),
-- D 商业化 16
('D','package_plan',0),('D','tenant_subscription',1),('D','tenant_usage_snapshot',1),
('D','subscription_order',1),('D','order_event',1),('D','payment_notify',0),
('D','refund_order',1),('D','refund_event',1),('D','refund_notify',0),
('D','invoice',1),('D','coupon',0),('D','coupon_redemption',1),
('D','channel_bill',0),('D','recon_diff',0),('D','platform_cost_record',0),
('D','dunning_task',1),
-- E 客服与协作 4
('E','support_ticket',1),('E','support_ticket_reply',1),('E','support_grant',1),('E','attachment',1),
-- F 治理与基础设施 6
('F','operation_log',0),('F','outbox_event',0),('F','notification',1),
('F','export_task',0),('F','notification_template',0),('F','notification_preference',1),
-- G 协作与内容 9
('G','chat_channel',1),('G','chat_message',1),('G','chat_read_cursor',1),
('G','project_folder',1),('G','project_file',1),('G','project_file_version',1),
('G','project_doc',1),('G','project_doc_version',1),('G','project_doc_comment',1);

-- ---------------------------------------------------------------------------
-- 期望清单 2：关键列（RBAC、金额、状态机、职责分离字段）
-- ---------------------------------------------------------------------------
CREATE TABLE _exp_col (
    table_name  varchar(64) NOT NULL,
    column_name varchar(64) NOT NULL,
    PRIMARY KEY (table_name, column_name)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

INSERT INTO _exp_col (table_name, column_name) VALUES
('sys_user','email'),('sys_user','password_hash'),('sys_user','status'),
('platform_admin','username'),('platform_admin','password'),('platform_admin','status'),
('tenant','tenant_code'),('tenant','plan_code'),('tenant','seat_limit'),('tenant','seat_used'),
('tenant','billing_status'),('tenant','lifecycle_stage'),
('tenant_member','user_id'),('tenant_member','team_role'),('tenant_member','owner_slot'),
('tenant_invite','invite_code'),('tenant_invite','expire_time'),('tenant_invite','status'),
('tenant_apply','apply_no'),('tenant_apply','reviewer_id'),('tenant_apply','status'),
('login_log','user_id'),('login_log','result'),
('permission','perm_code'),('permission','scope'),('permission','perm_type'),('permission','perm_group'),
('platform_role','role_code'),('platform_role','data_scope'),
('platform_menu','menu_code'),('platform_menu','route_path'),('platform_menu','perm_code'),
('platform_admin_role','role_code'),('platform_admin_role','super_slot'),
('tenant_role','role_code'),('tenant_role','role_type'),('tenant_role','data_scope'),
('tenant_menu','menu_code'),('tenant_menu','visible'),('tenant_menu','default_visible'),
('tenant_member_role','member_id'),('tenant_member_role','role_id'),
('role_template','role_code'),('role_template','version'),('role_template','permissions_json'),
('role_template','publish_status'),
('project','project_code'),('project','goal'),('project','owner_member_id'),('project','status'),
('project','verifier_policy'),('project','default_verifier_member_id'),
('sys_user','email_verified_at'),('sys_user','phone_verified_at'),
('user_session','session_id'),('user_session','expires_at'),('user_session','status'),
('verification_code','scene'),('verification_code','target'),('verification_code','code_hash'),
('chat_channel','channel_code'),('chat_message','msg_type'),('chat_message','sender_id'),
('chat_message','client_msg_id'),
('project_file','file_hash'),('project_file_version','file_hash'),
('chat_read_cursor','last_read_message_id'),
('project_folder','parent_id'),('project_file','storage_key'),('project_file','version_no'),
('project_file_version','storage_key'),('project_doc','content_json'),('project_doc','content_md'),('project_doc','status'),
('project_doc_version','content_json'),('project_doc_version','content_md'),
('project_doc_comment','block_id'),('project_doc_comment','resolved'),
('project_phase','retro_project_doc_id'),
('tenant_offboarding','request_no'),('tenant_offboarding','status'),('tenant_offboarding','data_package_key'),
('dunning_task','stage'),('dunning_task','next_run_at'),
('export_task','export_type'),('export_task','status'),('export_task','file_key'),
('notification_template','template_code'),('notification_template','content_tpl'),
('notification_preference','scene'),('notification_preference','enabled'),
('outbox_event','event_id'),('outbox_event','routing_key'),('outbox_event','sent_at'),
('project_apply','member_count'),('project_apply_member','suggest_role_code'),
('project_member','join_status'),('project_role','role_code'),('project_role','source_role_code'),
('project_menu','menu_code'),
('project_phase','owner_member_id'),('project_phase','accept_status'),
('phase_acceptance','round'),('phase_acceptance','applicant_id'),('phase_acceptance','result'),
('task','assignee_id'),('task','creator_id'),('task','verifier_id'),('task','status'),('task','version'),
('task_condition','required'),('task_condition','checked'),
('task_delay_apply','original_due'),('task_delay_apply','new_due'),('task_delay_apply','delay_days'),
('task_delay_apply','apply_times'),
('task_dependency','depends_on_task_id'),('task_dependency','dependency_type'),('task_dependency','lag_days'),
('week_plan','planned_hours'),('week_plan','capacity_hours'),
('daily_plan','planned_hours'),('daily_plan','actual_hours'),
('plan_item','plan_level'),('plan_item','plan_id'),('plan_item','task_id'),
('plan_item','member_id'),('plan_item','planned_hours'),
('package_plan','seat_price'),('package_plan','project_limit'),('package_plan','custom_role_limit'),
('tenant_subscription','seq'),('tenant_subscription','plan_code'),('tenant_subscription','period_start'),
('tenant_subscription','period_end'),('tenant_subscription','status'),
('subscription_order','subtotal'),('subscription_order','discount'),('subscription_order','coupon_amount'),
('subscription_order','payable_amount'),('subscription_order','grant_status'),
('payment_notify','trade_no'),('payment_notify','verify_pass'),('payment_notify','processed'),
('refund_order','refund_amount'),('refund_order','applicant_type'),('refund_order','reviewer_id'),
('refund_order','approver_id'),('refund_order','active_slot'),
('invoice','active_slot'),('package_plan','plan_version'),
('invoice','invoice_no'),('invoice','red_of_invoice_id'),('invoice','tax_rate'),
('coupon','code'),('coupon','coupon_type'),
('support_ticket','ticket_no'),('support_ticket','sla_status'),('support_ticket','assignee_id'),
('support_grant','request_status'),('support_grant','effective_to'),
('operation_log','log_type'),('operation_log','actor_type'),('operation_log','action'),
('outbox_event','aggregate_type'),('outbox_event','status'),
('notification','event_id'),('notification','send_status');

-- ---------------------------------------------------------------------------
-- 期望清单 2.1：性能索引（普通索引，支撑确定查询路径，见 docs/index-design.md §2）
-- ---------------------------------------------------------------------------
CREATE TABLE _exp_normindex (
    table_name varchar(64) NOT NULL,
    index_name varchar(64) NOT NULL,
    PRIMARY KEY (table_name, index_name)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

INSERT INTO _exp_normindex (table_name, index_name) VALUES
-- 任务的六条查询路径：看板 / 项目内某人 / 我的任务 / 待我验收 / 阶段 / 租户逾期
('task','idx_project_status_due'),
('task','idx_project_assignee'),
('task','idx_assignee_status'),
('task','idx_verifier_status'),
('task','idx_phase_status'),
('task','idx_tenant_due'),
-- 消息游标分页与项目检索
('chat_message','idx_channel_id'),
('chat_message','idx_project_time'),
-- 审计四个视角
('operation_log','idx_tenant_time'),
('operation_log','idx_actor_time'),
('operation_log','idx_action'),
('operation_log','idx_trace'),
-- 通知未读与重试
('notification','idx_receiver_read'),
('notification','idx_send_status'),
-- outbox 投递扫描与聚合追溯
('outbox_event','idx_status_retry'),
('outbox_event','idx_aggregate'),
-- 导出与催收的驱动索引
('export_task','idx_tenant_status'),
('export_task','idx_requester'),
('dunning_task','idx_due'),
-- 文件秒传与文档树
('project_file','idx_hash'),
('project_doc','idx_project_status');

-- ---------------------------------------------------------------------------
-- 期望清单 3：关键唯一约束（防重复、幂等、唯一超管、唯一 OWNER、在途退款）
-- ---------------------------------------------------------------------------
CREATE TABLE _exp_index (
    table_name  varchar(64) NOT NULL,
    index_name  varchar(64) NOT NULL,
    PRIMARY KEY (table_name, index_name)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

INSERT INTO _exp_index (table_name, index_name) VALUES
('sys_user','uk_email'),
('platform_admin','uk_username'),
('tenant','uk_tenant_code'),
('tenant_member','uk_tenant_user'),
('tenant_member','uk_tenant_owner'),
('tenant_invite','uk_invite_code'),
('tenant_apply','uk_apply_no'),
('permission','uk_perm_code'),
('platform_role','uk_role_code'),
('platform_menu','uk_menu_code'),
('platform_admin_role','uk_admin_role'),
('platform_admin_role','uk_super_slot'),
('tenant_role','uk_tenant_role_code'),
('tenant_menu','uk_tenant_menu'),
('project','uk_tenant_code'),
('project_apply_member','uk_apply_member'),
('project_phase','uk_project_phase_id'),
('phase_acceptance','uk_phase_applicant_round'),
('project_role','uk_project_role_code'),
('project_menu','uk_project_menu_code'),
('task_delay_apply','uk_apply_no'),
('task_delay_apply','uk_task_times'),
('task_dependency','uk_task_dep'),
('plan_item','uk_plan_task'),
('package_plan','uk_plan_code_version'),
('invoice','uk_order_active'),
('tenant_subscription','uk_tenant_seq'),
('subscription_order','uk_order_no'),
('subscription_order','uk_idem'),
('payment_notify','uk_channel_trade'),
('refund_order','uk_refund_no'),
('refund_order','uk_order_active'),
('invoice','uk_invoice_no'),
('support_ticket','uk_ticket_no'),
('notification','uk_event_receiver'),
('user_session','uk_session_id'),
('chat_channel','uk_project_channel'),
('chat_read_cursor','uk_channel_member'),
('project_folder','uk_folder_name'),
('project_file','uk_file_name'),
('project_file_version','uk_file_version'),
('project_doc','uk_doc_title'),
('project_doc_version','uk_doc_version'),
('chat_message','uk_client_msg'),
('tenant_offboarding','uk_request_no'),
('dunning_task','uk_order_stage'),
('export_task','uk_task_no'),
('notification_template','uk_template_code'),
('notification_preference','uk_member_scene_channel'),
('outbox_event','uk_event_id');

-- ---------------------------------------------------------------------------
-- 期望清单 4：CHECK 约束（职责分离、时间倒挂、金额非负）
-- ---------------------------------------------------------------------------
CREATE TABLE _exp_check (
    table_name      varchar(64) NOT NULL,
    constraint_name varchar(64) NOT NULL,
    PRIMARY KEY (table_name, constraint_name)
) ENGINE = MEMORY DEFAULT CHARSET = utf8mb4;

INSERT INTO _exp_check (table_name, constraint_name) VALUES
('tenant_apply','chk_tenant_apply_sep'),
('project_apply','chk_project_apply_sep'),
('phase_acceptance','chk_phase_accept_sep'),
('phase_acceptance','chk_phase_round'),
('task','chk_task_no_self_verify'),
('task','chk_task_hours'),
('task_delay_apply','chk_delay_separation'),
('task_delay_apply','chk_delay_forward'),
('task_delay_apply','chk_delay_days'),
('task_dependency','chk_dep_not_self'),
('task_dependency','chk_dep_type'),
('plan_item','chk_plan_level'),
('plan_item','chk_plan_item_hours'),
('week_plan','chk_week_hours'),
('daily_plan','chk_daily_hours'),
('subscription_order','chk_order_amount'),
('refund_order','chk_refund_amount'),
('refund_order','chk_refund_applicant_type'),
('refund_order','chk_refund_three_sep'),
('support_grant','chk_grant_window'),
('support_grant','chk_grant_24h'),
('project','chk_verifier_policy'),
('project','chk_project_verifier'),
('tenant_offboarding','chk_offboard_sep');

-- ===========================================================================
-- A. 基础配置
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'A 基础', '表数量（BASE TABLE）', '81',
       COUNT(*), IF(COUNT(*) = 81, 'PASS', 'FAIL')
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' AND table_name NOT LIKE '\_%';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'A 基础', '非 InnoDB 引擎的表', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' AND table_name NOT LIKE '\_%' AND engine <> 'InnoDB';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'A 基础', '字符集非 utf8mb4 的表', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' AND table_name NOT LIKE '\_%'
  AND table_collation NOT LIKE 'utf8mb4%';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'A 基础', '缺少主键的表', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM information_schema.tables t
WHERE t.table_schema = DATABASE() AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%'
  AND NOT EXISTS (SELECT 1 FROM information_schema.table_constraints c
                  WHERE c.table_schema = t.table_schema AND c.table_name = t.table_name
                    AND c.constraint_type = 'PRIMARY KEY');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'A 基础', '数据库默认字符集', 'utf8mb4',
       DEFAULT_CHARACTER_SET_NAME, IF(DEFAULT_CHARACTER_SET_NAME = 'utf8mb4', 'PASS', 'FAIL')
FROM information_schema.schemata WHERE schema_name = DATABASE();

-- ===========================================================================
-- B. 表清单：缺失 / 多余
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'B 表清单', CONCAT('缺失表 · ', e.table_name, '（模块 ', e.module, '）'), '存在', '缺失', 'FAIL'
FROM _exp_table e
WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables t
                  WHERE t.table_schema = DATABASE() AND t.table_name = e.table_name
                    AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'B 表清单', CONCAT('多余表 · ', t.table_name), '不存在', '存在', 'FAIL'
FROM information_schema.tables t
WHERE t.table_schema = DATABASE() AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%'
  AND NOT EXISTS (SELECT 1 FROM _exp_table e WHERE e.table_name = t.table_name);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'B 表清单', '表清单与期望一致（81 张）', '无缺失且无多余',
       CONCAT('缺失 ', (SELECT COUNT(*) FROM _exp_table e WHERE NOT EXISTS (
                   SELECT 1 FROM information_schema.tables t WHERE t.table_schema = DATABASE()
                     AND t.table_name = e.table_name AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%')),
              ' / 多余 ', (SELECT COUNT(*) FROM information_schema.tables t
                   WHERE t.table_schema = DATABASE() AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%'
                     AND NOT EXISTS (SELECT 1 FROM _exp_table e WHERE e.table_name = t.table_name))),
       IF((SELECT COUNT(*) FROM _exp_table e WHERE NOT EXISTS (
              SELECT 1 FROM information_schema.tables t WHERE t.table_schema = DATABASE()
                AND t.table_name = e.table_name AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%')) = 0
          AND (SELECT COUNT(*) FROM information_schema.tables t
               WHERE t.table_schema = DATABASE() AND t.table_type = 'BASE TABLE' AND t.table_name NOT LIKE '\_%'
                 AND NOT EXISTS (SELECT 1 FROM _exp_table e WHERE e.table_name = t.table_name)) = 0,
          'PASS', 'FAIL');

-- ===========================================================================
-- C. 关键列存在性
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'C 关键列', CONCAT('缺失列 · ', c.table_name, '.', c.column_name), '存在', '缺失', 'FAIL'
FROM _exp_col c
WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns col
                  WHERE col.table_schema = DATABASE() AND col.table_name = c.table_name
                    AND col.column_name = c.column_name);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'C 关键列', '关键列齐全', CONCAT((SELECT COUNT(*) FROM _exp_col), ' 项全部存在'),
       CONCAT(COUNT(*), ' 项缺失'),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM _exp_col c
WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns col
                  WHERE col.table_schema = DATABASE() AND col.table_name = c.table_name
                    AND col.column_name = c.column_name);

-- ===========================================================================
-- D. 列类型与生成列
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 类型', '金额/价格列非 decimal', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND (column_name LIKE '%amount%' OR column_name LIKE '%price%'
       OR column_name IN ('subtotal', 'discount', 'fee', 'cost'))
  AND data_type NOT IN ('decimal', 'bigint', 'int');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 类型', '生成列 · tenant_member.owner_slot', 'VIRTUAL GENERATED',
       IFNULL(MAX(extra), '缺失'),
       IF(MAX(extra) LIKE '%GENERATED%', 'PASS', 'FAIL')
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'tenant_member' AND column_name = 'owner_slot';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 类型', '生成列 · platform_admin_role.super_slot', 'VIRTUAL GENERATED',
       IFNULL(MAX(extra), '缺失'),
       IF(MAX(extra) LIKE '%GENERATED%', 'PASS', 'FAIL')
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'platform_admin_role' AND column_name = 'super_slot';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 类型', '生成列 · refund_order.active_slot', 'VIRTUAL GENERATED',
       IFNULL(MAX(extra), '缺失'),
       IF(MAX(extra) LIKE '%GENERATED%', 'PASS', 'FAIL')
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'refund_order' AND column_name = 'active_slot';

-- ===========================================================================
-- D2. 性能索引（普通索引存在性 + 冗余检测）
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 索引', CONCAT('缺失性能索引 · ', i.table_name, '.', i.index_name), '存在', '缺失', 'FAIL'
FROM _exp_normindex i
WHERE NOT EXISTS (SELECT 1 FROM information_schema.statistics s
                  WHERE s.table_schema = DATABASE() AND s.table_name = i.table_name
                    AND s.index_name = i.index_name);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 索引', '性能索引齐全', CONCAT((SELECT COUNT(*) FROM _exp_normindex), ' 个全部存在'),
       CONCAT(COUNT(*), ' 个缺失'), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM _exp_normindex i
WHERE NOT EXISTS (SELECT 1 FROM information_schema.statistics s
                  WHERE s.table_schema = DATABASE() AND s.table_name = i.table_name
                    AND s.index_name = i.index_name);

-- 冗余检测：某普通索引的列是另一索引的严格前缀（唯一键不参与，唯一键还承担约束）
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'D 索引', '冗余索引（前缀被覆盖）', '0 条', CONCAT(COUNT(*), ' 条：', IFNULL(GROUP_CONCAT(CONCAT(t.tbl, '.', t.idx, ' ⊂ ', t.cov) SEPARATOR '; '), '无')),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (
    SELECT DISTINCT a.table_name AS tbl, a.index_name AS idx, b.index_name AS cov
    FROM (
        SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
        FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND index_name <> 'PRIMARY' AND non_unique = 1
        GROUP BY table_name, index_name
    ) a
    JOIN (
        SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
        FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND index_name <> 'PRIMARY'
        GROUP BY table_name, index_name
    ) b
      ON a.table_name = b.table_name
     AND a.index_name <> b.index_name
     AND b.cols LIKE CONCAT(a.cols, ',%')
) t;

-- ===========================================================================
-- E. 唯一约束
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'E 唯一键', CONCAT('缺失唯一键 · ', i.table_name, '.', i.index_name), '存在', '缺失', 'FAIL'
FROM _exp_index i
WHERE NOT EXISTS (SELECT 1 FROM information_schema.statistics s
                  WHERE s.table_schema = DATABASE() AND s.table_name = i.table_name
                    AND s.index_name = i.index_name AND s.non_unique = 0);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'E 唯一键', '关键唯一键齐全', CONCAT((SELECT COUNT(*) FROM _exp_index), ' 个全部存在'),
       CONCAT(COUNT(*), ' 个缺失'),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM _exp_index i
WHERE NOT EXISTS (SELECT 1 FROM information_schema.statistics s
                  WHERE s.table_schema = DATABASE() AND s.table_name = i.table_name
                    AND s.index_name = i.index_name AND s.non_unique = 0);

-- ===========================================================================
-- F. CHECK 约束
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'F 约束', CONCAT('缺失 CHECK · ', k.table_name, '.', k.constraint_name), '存在', '缺失', 'FAIL'
FROM _exp_check k
WHERE NOT EXISTS (
    SELECT 1
    FROM information_schema.check_constraints c
    JOIN information_schema.table_constraints t
      ON t.constraint_schema = c.constraint_schema
     AND t.constraint_name = c.constraint_name
     AND t.constraint_type = 'CHECK'
    WHERE c.constraint_schema = DATABASE() AND t.table_name = k.table_name
      AND c.constraint_name = k.constraint_name
);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'F 约束', '关键 CHECK 齐全', CONCAT((SELECT COUNT(*) FROM _exp_check), ' 个全部存在'),
       CONCAT(COUNT(*), ' 个缺失'),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM _exp_check k
WHERE NOT EXISTS (
    SELECT 1
    FROM information_schema.check_constraints c
    JOIN information_schema.table_constraints t
      ON t.constraint_schema = c.constraint_schema
     AND t.constraint_name = c.constraint_name
     AND t.constraint_type = 'CHECK'
    WHERE c.constraint_schema = DATABASE() AND t.table_name = k.table_name
      AND c.constraint_name = k.constraint_name
);

-- ===========================================================================
-- G. 租户隔离：必须带 tenant_id 且有索引
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'G 租户隔离', CONCAT('缺 tenant_id · ', e.table_name), '有', '无', 'FAIL'
FROM _exp_table e
WHERE e.need_tenant = 1
  AND NOT EXISTS (SELECT 1 FROM information_schema.columns c
                  WHERE c.table_schema = DATABASE() AND c.table_name = e.table_name
                    AND c.column_name = 'tenant_id');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'G 租户隔离', CONCAT('tenant_id 无索引 · ', c.table_name), '有索引', '无索引', 'FAIL'
FROM information_schema.columns c
WHERE c.table_schema = DATABASE() AND c.column_name = 'tenant_id'
  AND EXISTS (SELECT 1 FROM _exp_table e WHERE e.table_name = c.table_name AND e.need_tenant = 1)
  AND NOT EXISTS (SELECT 1 FROM information_schema.statistics s
                  WHERE s.table_schema = c.table_schema AND s.table_name = c.table_name
                    AND s.column_name = 'tenant_id' AND s.seq_in_index = 1);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'G 租户隔离', '应带 tenant_id 的表全部合规', CONCAT((SELECT COUNT(*) FROM _exp_table WHERE need_tenant = 1), ' 张'),
       CONCAT((SELECT COUNT(*) FROM _exp_table WHERE need_tenant = 1), ' 张'),
       IF((SELECT COUNT(*) FROM _exp_table e WHERE e.need_tenant = 1 AND NOT EXISTS (
              SELECT 1 FROM information_schema.columns c WHERE c.table_schema = DATABASE()
                AND c.table_name = e.table_name AND c.column_name = 'tenant_id')) = 0,
          'PASS', 'FAIL');

-- ===========================================================================
-- H. RBAC 完整性
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '权限目录总数（三域合计）', '>= 60',
       COUNT(*), IF(COUNT(*) >= 60, 'PASS', 'FAIL')
FROM permission;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '权限目录分域覆盖', 'PLATFORM/TENANT/PROJECT 各>=1',
       CONCAT('PLATFORM=', SUM(scope = 'PLATFORM'), ' / TENANT=', SUM(scope = 'TENANT'),
              ' / PROJECT=', SUM(scope = 'PROJECT')),
       IF(SUM(scope = 'PLATFORM') > 0 AND SUM(scope = 'TENANT') > 0 AND SUM(scope = 'PROJECT') > 0, 'PASS', 'FAIL')
FROM permission;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '平台角色数（超管+客服）', '2',
       COUNT(*), IF(COUNT(*) = 2, 'PASS', 'FAIL')
FROM platform_role WHERE is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '唯一超管必须恰好 1 个', '1',
       COUNT(*), IF(COUNT(*) = 1, 'PASS', 'FAIL')
FROM platform_admin_role WHERE role_code = 'PLATFORM_SUPER_ADMIN';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '平台角色权限绑定越域（引用非 PLATFORM 权限码）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM platform_role_permission rp
WHERE NOT EXISTS (SELECT 1 FROM permission p
                  WHERE p.perm_code = rp.perm_code AND p.scope = 'PLATFORM');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '租户角色权限绑定越域（引用非 TENANT 权限码）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM tenant_role_permission rp
WHERE NOT EXISTS (SELECT 1 FROM permission p
                  WHERE p.perm_code = rp.perm_code AND p.scope = 'TENANT');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '项目角色权限绑定越域（引用非 PROJECT 权限码）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_role_permission rp
WHERE NOT EXISTS (SELECT 1 FROM permission p
                  WHERE p.perm_code = rp.perm_code AND p.scope = 'PROJECT');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '没有任何权限的角色数（平台/租户/项目）', '0',
       (SELECT COUNT(*) FROM platform_role r WHERE r.is_deleted = 0
            AND NOT EXISTS (SELECT 1 FROM platform_role_permission x WHERE x.role_id = r.id))
     + (SELECT COUNT(*) FROM tenant_role r WHERE r.is_deleted = 0
            AND NOT EXISTS (SELECT 1 FROM tenant_role_permission x WHERE x.role_id = r.id))
     + (SELECT COUNT(*) FROM project_role r WHERE r.is_deleted = 0
            AND NOT EXISTS (SELECT 1 FROM project_role_permission x WHERE x.role_id = r.id)),
       IF((SELECT COUNT(*) FROM platform_role r WHERE r.is_deleted = 0
              AND NOT EXISTS (SELECT 1 FROM platform_role_permission x WHERE x.role_id = r.id))
        + (SELECT COUNT(*) FROM tenant_role r WHERE r.is_deleted = 0
              AND NOT EXISTS (SELECT 1 FROM tenant_role_permission x WHERE x.role_id = r.id))
        + (SELECT COUNT(*) FROM project_role r WHERE r.is_deleted = 0
              AND NOT EXISTS (SELECT 1 FROM project_role_permission x WHERE x.role_id = r.id)) = 0,
          'PASS', 'FAIL');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '团队角色只剩组长/成员', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM tenant_role
WHERE is_deleted = 0 AND role_code NOT IN ('TENANT_OWNER','TENANT_MEMBER');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '项目角色只剩负责人/成员', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_role
WHERE is_deleted = 0 AND role_code NOT IN ('PROJECT_LEAD','PROJECT_MEMBER');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '菜单绑定了不存在的权限码', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (
    SELECT perm_code FROM platform_menu WHERE perm_code IS NOT NULL AND is_deleted = 0
    UNION ALL
    SELECT perm_code FROM tenant_menu WHERE perm_code IS NOT NULL
    UNION ALL
    SELECT perm_code FROM project_menu WHERE perm_code IS NOT NULL
) m
WHERE NOT EXISTS (SELECT 1 FROM permission p WHERE p.perm_code = m.perm_code);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '超管权限并集 = 启用的 PLATFORM 权限', CONCAT((SELECT COUNT(*) FROM permission WHERE scope = 'PLATFORM' AND status = 1), ' 条'),
       CONCAT((SELECT COUNT(*) FROM platform_role_permission rp
               JOIN platform_role r ON r.id = rp.role_id
               WHERE r.role_code = 'PLATFORM_SUPER_ADMIN'), ' 条'),
       IF((SELECT COUNT(*) FROM platform_role_permission rp
           JOIN platform_role r ON r.id = rp.role_id
           WHERE r.role_code = 'PLATFORM_SUPER_ADMIN') = (SELECT COUNT(*) FROM permission WHERE scope = 'PLATFORM' AND status = 1),
          'PASS', 'FAIL');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '每个租户恰好 1 个 OWNER', '0 个租户不满足',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (SELECT tenant_id, SUM(team_role = 'OWNER' AND is_deleted = 0) AS c
      FROM tenant_member GROUP BY tenant_id HAVING c <> 1) x;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '成员-角色关联指向不存在的主体/角色', '0',
       (SELECT COUNT(*) FROM tenant_member_role mr
        WHERE NOT EXISTS (SELECT 1 FROM tenant_member m WHERE m.id = mr.member_id)
           OR NOT EXISTS (SELECT 1 FROM tenant_role r WHERE r.id = mr.role_id))
     + (SELECT COUNT(*) FROM project_member_role mr
        WHERE NOT EXISTS (SELECT 1 FROM project_member m WHERE m.project_id = mr.project_id AND m.member_id = mr.member_id)
           OR NOT EXISTS (SELECT 1 FROM project_role r WHERE r.id = mr.role_id)),
       IF((SELECT COUNT(*) FROM tenant_member_role mr
           WHERE NOT EXISTS (SELECT 1 FROM tenant_member m WHERE m.id = mr.member_id)
              OR NOT EXISTS (SELECT 1 FROM tenant_role r WHERE r.id = mr.role_id))
        + (SELECT COUNT(*) FROM project_member_role mr
           WHERE NOT EXISTS (SELECT 1 FROM project_member m WHERE m.project_id = mr.project_id AND m.member_id = mr.member_id)
              OR NOT EXISTS (SELECT 1 FROM project_role r WHERE r.id = mr.role_id)) = 0,
          'PASS', 'FAIL');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'H RBAC', '菜单与角色可见性关联指向不存在的菜单', '0',
       (SELECT COUNT(*) FROM platform_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM platform_menu m WHERE m.id = rm.menu_id))
     + (SELECT COUNT(*) FROM tenant_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM tenant_menu m WHERE m.id = rm.menu_id))
     + (SELECT COUNT(*) FROM project_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM project_menu m WHERE m.id = rm.menu_id)),
       IF((SELECT COUNT(*) FROM platform_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM platform_menu m WHERE m.id = rm.menu_id))
        + (SELECT COUNT(*) FROM tenant_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM tenant_menu m WHERE m.id = rm.menu_id))
        + (SELECT COUNT(*) FROM project_role_menu rm WHERE NOT EXISTS (SELECT 1 FROM project_menu m WHERE m.id = rm.menu_id)) = 0,
          'PASS', 'FAIL');

-- ===========================================================================
-- I. 种子数据完整性
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '平台账号（超管+客服）', '2', COUNT(*), IF(COUNT(*) = 2, 'PASS', 'FAIL')
FROM platform_admin WHERE is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '平台菜单（MVP 8 项）', '8', COUNT(*), IF(COUNT(*) = 8, 'PASS', 'FAIL')
FROM platform_menu WHERE is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '上架套餐（仅 TEAM）', '1', COUNT(*), IF(COUNT(*) = 1, 'PASS', 'FAIL')
FROM package_plan WHERE status = 1;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '演示租户（星舟科技）', '1', COUNT(*), IF(COUNT(*) = 1, 'PASS', 'FAIL')
FROM tenant WHERE tenant_code = 'TENANT-001';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '演示团队成员', '12', COUNT(*), IF(COUNT(*) = 12, 'PASS', 'FAIL')
FROM tenant_member WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '团队角色（组长 + 成员）', '2', COUNT(*), IF(COUNT(*) = 2, 'PASS', 'FAIL')
FROM tenant_role WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '团队菜单（BOSS 9 项可见）', '9', COUNT(*), IF(COUNT(*) = 9, 'PASS', 'FAIL')
FROM tenant_menu WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND visible = 1;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '成员菜单（6 项可见）', '6', COUNT(*), IF(COUNT(*) = 6, 'PASS', 'FAIL')
FROM tenant_role_menu rm
JOIN tenant_role r ON r.id = rm.role_id
JOIN tenant_menu m ON m.id = rm.menu_id
WHERE r.role_code = 'TENANT_MEMBER' AND r.is_deleted = 0 AND rm.visible = 1;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '平台客服权限（仅租户/订单/工单）', '10', COUNT(*), IF(COUNT(*) = 10, 'PASS', 'FAIL')
FROM platform_role_permission rp
JOIN platform_role r ON r.id = rp.role_id
WHERE r.role_code = 'PLATFORM_SUPPORT';

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', 'TEAM 套餐为 200 元 / 20 席 / 30 天', '1', COUNT(*), IF(COUNT(*) = 1, 'PASS', 'FAIL')
FROM package_plan
WHERE plan_code = 'TEAM' AND status = 1 AND monthly_price = 200.00 AND seat_limit = 20;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '团队菜单包含订单、不包含角色权限', '1',
       IF((SELECT COUNT(*) FROM tenant_menu WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND menu_code = 'team:billing' AND visible = 1) = 1
          AND (SELECT COUNT(*) FROM tenant_menu WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND menu_code = 'team:roles' AND visible = 1) = 0, 1, 0),
       IF((SELECT COUNT(*) FROM tenant_menu WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND menu_code = 'team:billing' AND visible = 1) = 1
          AND (SELECT COUNT(*) FROM tenant_menu WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND menu_code = 'team:roles' AND visible = 1) = 0,
          'PASS', 'FAIL');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '演示项目', '9', COUNT(*), IF(COUNT(*) = 9, 'PASS', 'FAIL')
FROM project WHERE tenant_id = (SELECT id FROM tenant WHERE tenant_code = 'TENANT-001') AND is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '项目模板（已移除）', '0', COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_template;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '项目模板预置角色（已移除）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_template_role;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '项目申请单（含 1 待审 + 1 已通过）', '2',
       COUNT(*), IF(COUNT(*) = 2, 'PASS', 'FAIL')
FROM project_apply;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '任务依赖', '>= 2', COUNT(*), IF(COUNT(*) >= 2, 'PASS', 'FAIL')
FROM task_dependency;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '计划条目（任务挂进周/日计划）', '>= 4',
       COUNT(*), IF(COUNT(*) >= 4, 'PASS', 'FAIL')
FROM plan_item;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '客服工单', '3', COUNT(*), IF(COUNT(*) = 3, 'PASS', 'FAIL')
FROM support_ticket WHERE is_deleted = 0;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'I 种子', '每个租户都有 ACTIVE 订阅快照', '0 个租户缺少',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM tenant t
WHERE t.is_deleted = 0
  AND NOT EXISTS (SELECT 1 FROM tenant_subscription s WHERE s.tenant_id = t.id AND s.status = 'ACTIVE');

-- ===========================================================================
-- J. 业务一致性（种子数据层面）
-- ===========================================================================
INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '任务存在自验（验收人=负责人）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM task
WHERE verifier_id IS NOT NULL AND verifier_id = assignee_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '退款初审人与终审人相同（同属平台账号）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM refund_order
WHERE reviewer_id IS NOT NULL AND approver_id IS NOT NULL AND reviewer_id = approver_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '同一订单存在多笔在途退款', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (SELECT order_no FROM refund_order
      WHERE status IN ('APPLIED', 'REVIEWING', 'APPROVED', 'REFUNDING')
      GROUP BY order_no HAVING COUNT(*) > 1) x;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '项目缺负责人', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project WHERE is_deleted = 0 AND owner_member_id IS NULL;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '项目负责人不在项目成员中', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project p
WHERE p.is_deleted = 0 AND p.owner_member_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM project_member m
                  WHERE m.project_id = p.id AND m.member_id = p.owner_member_id AND m.join_status = 'ACTIVE');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '任务负责人不是项目成员', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM task t
WHERE t.is_deleted = 0
  AND NOT EXISTS (SELECT 1 FROM project_member m
                  WHERE m.project_id = t.project_id AND m.member_id = t.assignee_id AND m.join_status = 'ACTIVE');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '任务无完成条件', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM task t
WHERE t.is_deleted = 0
  AND NOT EXISTS (SELECT 1 FROM task_condition c WHERE c.task_id = t.id AND c.required = 1);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '订单金额口径错误（应付≠小计-折扣-券）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM subscription_order
WHERE payable_amount <> subtotal - discount - coupon_amount;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '退款金额超过订单实付', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM refund_order r
JOIN subscription_order o ON o.order_no = r.order_no
WHERE r.refund_amount > o.payable_amount;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '任务所属阶段不属于该任务的项目', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM task t
JOIN project_phase p ON p.id = t.phase_id
WHERE t.is_deleted = 0 AND t.phase_id IS NOT NULL AND p.project_id <> t.project_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '计划条目指向不存在的任务', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM plan_item pi
WHERE NOT EXISTS (SELECT 1 FROM task t WHERE t.id = pi.task_id);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '计划条目指向不存在的周/日计划', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM plan_item pi
WHERE (pi.plan_level = 'WEEK' AND NOT EXISTS (SELECT 1 FROM week_plan w WHERE w.id = pi.plan_id))
   OR (pi.plan_level = 'DAY'  AND NOT EXISTS (SELECT 1 FROM daily_plan d WHERE d.id = pi.plan_id));

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '计划条目承接人与计划成员不一致', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM plan_item pi
WHERE (pi.plan_level = 'WEEK' AND NOT EXISTS (
          SELECT 1 FROM week_plan w WHERE w.id = pi.plan_id AND w.member_id = pi.member_id))
   OR (pi.plan_level = 'DAY' AND NOT EXISTS (
          SELECT 1 FROM daily_plan d WHERE d.id = pi.plan_id AND d.member_id = pi.member_id));

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '计划条目所属项目与任务所属项目不一致', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM plan_item pi
JOIN task t ON t.id = pi.task_id
WHERE pi.project_id <> t.project_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '计划条目工时合计超过计划工时', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (
    SELECT pi.plan_level, pi.plan_id, SUM(pi.planned_hours) AS item_hours,
           MAX(CASE WHEN pi.plan_level = 'WEEK' THEN wk.planned_hours ELSE dp.planned_hours END) AS plan_hours
    FROM plan_item pi
    LEFT JOIN week_plan wk ON pi.plan_level = 'WEEK' AND wk.id = pi.plan_id
    LEFT JOIN daily_plan dp ON pi.plan_level = 'DAY' AND dp.id = pi.plan_id
    GROUP BY pi.plan_level, pi.plan_id
) s
WHERE s.plan_hours IS NOT NULL AND s.item_hours > s.plan_hours;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '任务依赖两跳成环（A→B 且 B→A）', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM task_dependency a
JOIN task_dependency b
  ON b.task_id = a.depends_on_task_id AND b.depends_on_task_id = a.task_id
WHERE a.task_id < b.task_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '项目申请预招募成员指向不存在的主体', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_apply_member am
WHERE NOT EXISTS (SELECT 1 FROM project_apply a WHERE a.id = am.apply_id)
   OR NOT EXISTS (SELECT 1 FROM tenant_member m WHERE m.id = am.member_id);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '同一订单存在多张有效发票', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM (SELECT order_no FROM invoice
      WHERE status IN ('PENDING', 'ISSUED')
      GROUP BY order_no HAVING COUNT(*) > 1) x;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '客服只读授权窗口超过 24 小时', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM support_grant
WHERE effective_to > DATE_ADD(effective_from, INTERVAL 24 HOUR);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '日计划所属周计划与该日期不在同一周', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM daily_plan d
JOIN week_plan w ON w.id = d.week_plan_id
WHERE YEARWEEK(d.plan_date, 1) <> YEARWEEK(w.week_start, 1);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '指定验收人不是项目在册成员', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project p
WHERE p.is_deleted = 0 AND p.default_verifier_member_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM project_member m
                  WHERE m.project_id = p.id AND m.member_id = p.default_verifier_member_id
                    AND m.join_status = 'ACTIVE');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '群聊频道与消息的项目不一致', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM chat_message m
JOIN chat_channel c ON c.id = m.channel_id
WHERE m.project_id <> c.project_id;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '文档评论指向不存在的文档', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_doc_comment c
WHERE NOT EXISTS (SELECT 1 FROM project_doc d WHERE d.id = c.doc_id);

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '已发布文档缺少块结构', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_doc
WHERE status = 'PUBLISHED' AND content_json IS NULL;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '待执行催收任务缺下次执行时间', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM dunning_task
WHERE status IN ('PENDING', 'RUNNING') AND next_run_at IS NULL;

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '导出任务成功但没有文件', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM export_task
WHERE status = 'SUCCESS' AND (file_key IS NULL OR file_key = '');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '注销已交付但没有数据包', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM tenant_offboarding
WHERE status IN ('READY', 'COMPLETED') AND (data_package_key IS NULL OR data_package_key = '');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '用户消息缺少客户端幂等键', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM chat_message
WHERE msg_type <> 'SYSTEM' AND (client_msg_id IS NULL OR client_msg_id = '');

INSERT INTO _check (section, item, expected, actual, result)
SELECT 'J 业务', '文件当前版本号与最新历史版本不一致', '0',
       COUNT(*), IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM project_file f
WHERE f.is_deleted = 0 AND f.storage_key IS NOT NULL
  AND f.version_no <> (SELECT MAX(v.version_no) FROM project_file_version v WHERE v.file_id = f.id);

-- ===========================================================================
-- 汇总输出
-- ===========================================================================
SELECT '========== 校验明细 ==========' AS '';
SELECT section AS '分区', item AS '检查项', expected AS '期望', actual AS '实际', result AS '结果'
FROM _check ORDER BY seq;

SELECT '========== 失败明细 ==========' AS '';
SELECT section AS '分区', item AS '检查项', expected AS '期望', actual AS '实际'
FROM _check WHERE result = 'FAIL' ORDER BY seq;

SELECT '========== 汇总 ==========' AS '';
SELECT COUNT(*) AS '检查项总数',
       SUM(result = 'PASS') AS 'PASS',
       SUM(result = 'FAIL') AS 'FAIL',
       IF(SUM(result = 'FAIL') = 0, 'ALL PASS', 'HAS FAILURE') AS '结论'
FROM _check;

SELECT IF(COUNT(*) = 0, 'ALL PASS · 建表与种子数据全部合规', CONCAT('FAIL · ', COUNT(*), ' 项未通过，见上方失败明细')) AS '最终结论'
FROM _check WHERE result = 'FAIL';

DROP TABLE IF EXISTS _check;
DROP TABLE IF EXISTS _exp_table;
DROP TABLE IF EXISTS _exp_col;
DROP TABLE IF EXISTS _exp_index;
DROP TABLE IF EXISTS _exp_normindex;
DROP TABLE IF EXISTS _exp_check;
