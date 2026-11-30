-- ============================================================
-- 04 业务域
-- 阶段 / 任务 / 完成条件 / 周计划 / 日计划 / 评论 / 通知
-- 所有表带 tenant_id，任务与计划带 version 做乐观锁
-- ============================================================

-- 项目阶段
CREATE TABLE project_phase (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    phase_name  varchar(64)     NOT NULL COMMENT '阶段名称',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序',
    start_date  date                     DEFAULT NULL COMMENT '开始日期',
    end_date    date                     DEFAULT NULL COMMENT '结束日期',
    status      varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / DOING / DONE',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_project (project_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目阶段';

-- 任务：唯一负责人 + 至少 1 条完成条件
CREATE TABLE task (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    project_id    bigint unsigned NOT NULL COMMENT '项目',
    phase_id      bigint unsigned          DEFAULT NULL COMMENT '阶段',
    task_title    varchar(200)    NOT NULL COMMENT '任务标题',
    task_desc     text                     COMMENT '描述',
    assignee_id   bigint unsigned NOT NULL COMMENT '唯一负责人，对象指派第三层',
    creator_id    bigint unsigned NOT NULL COMMENT '创建人，验收时用于职责分离',
    verifier_id   bigint unsigned          DEFAULT NULL COMMENT '验收人：项目负责人或阶段负责人',
    priority      varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW / NORMAL / HIGH / URGENT',
    status        varchar(24)     NOT NULL DEFAULT 'TODO' COMMENT 'TODO / DOING / SUBMITTED / DONE / REJECTED / REOPENED',
    due_date      date                     DEFAULT NULL COMMENT '截止日期',
    submitted_at  datetime                 DEFAULT NULL COMMENT '提交时间',
    verified_at   datetime                 DEFAULT NULL COMMENT '验收时间',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '退回原因',
    version       int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_project_status (project_id, status),
    KEY idx_assignee (assignee_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务';

-- 任务协作者：对象指派第三层，协作者可参与但职责分离仍以负责人为准
CREATE TABLE task_collaborator (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    task_id     bigint unsigned NOT NULL COMMENT '任务',
    member_id   bigint unsigned NOT NULL COMMENT '协作者',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_collaborator (task_id, member_id),
    KEY idx_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务协作者';

-- 完成条件：至少 1 条必选，未满足不能提交
CREATE TABLE task_condition (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    task_id     bigint unsigned NOT NULL COMMENT '任务',
    content     varchar(255)    NOT NULL COMMENT '条件内容',
    required    tinyint         NOT NULL DEFAULT 1 COMMENT '1 必选',
    checked     tinyint         NOT NULL DEFAULT 0 COMMENT '1 已勾选',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_task (task_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务完成条件';

-- 周计划：项目 / 阶段维度
CREATE TABLE week_plan (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    phase_id    bigint unsigned          DEFAULT NULL COMMENT '阶段',
    member_id   bigint unsigned NOT NULL COMMENT '成员',
    week_start  date            NOT NULL COMMENT '周一日期',
    content     text                     COMMENT '计划内容',
    status      varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / SUBMITTED / REVIEWED',
    version     int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_member_week (member_id, week_start)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='周计划';

-- 日计划：成员维度
CREATE TABLE daily_plan (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    week_plan_id bigint unsigned          DEFAULT NULL COMMENT '关联周计划',
    member_id    bigint unsigned NOT NULL COMMENT '成员',
    plan_date    date            NOT NULL COMMENT '日期',
    content      text                     COMMENT '计划内容',
    report       text                     COMMENT '日报回写',
    version      int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_member_date (member_id, plan_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='日计划';

-- 协作评论
CREATE TABLE task_comment (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    task_id      bigint unsigned NOT NULL COMMENT '任务',
    member_id    bigint unsigned NOT NULL COMMENT '评论人',
    content      text            NOT NULL COMMENT '内容',
    content_type varchar(16)     NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT / IMAGE / FILE',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_task (task_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务评论';

-- 通知：MQ 异步投递，event_id 幂等
CREATE TABLE notification (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    event_id   varchar(64)     NOT NULL COMMENT '事件 ID，消费幂等键',
    receiver_id bigint unsigned NOT NULL COMMENT '接收人',
    title      varchar(128)    NOT NULL COMMENT '标题',
    content    varchar(512)             DEFAULT NULL COMMENT '内容',
    biz_type   varchar(32)              DEFAULT NULL COMMENT '业务类型',
    biz_id     bigint unsigned          DEFAULT NULL COMMENT '业务 ID',
    read_flag  tinyint         NOT NULL DEFAULT 0 COMMENT '1 已读',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_receiver (event_id, receiver_id),
    KEY idx_receiver_read (receiver_id, read_flag)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='通知';

-- 审计日志：租户域写操作
CREATE TABLE tenant_audit_log (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned          DEFAULT NULL COMMENT '项目',
    operator_id bigint unsigned NOT NULL COMMENT '操作人',
    action      varchar(64)     NOT NULL COMMENT '动作，如 role.assign',
    target_type varchar(32)              DEFAULT NULL COMMENT '对象类型',
    target_id   bigint unsigned          DEFAULT NULL COMMENT '对象 ID',
    detail      varchar(1024)            DEFAULT NULL COMMENT '脱敏后的详情',
    ip          varchar(64)              DEFAULT NULL COMMENT '来源 IP',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_tenant_time (tenant_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户审计日志';
