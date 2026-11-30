-- ============================================================
-- 05 协作与客服域（关系型补充）
-- 承接 prototype 中的：邀请激活 / 任务延期 / 客服工单 / 客服只读授权 / 附件 / 任务事件
-- 判据：需要 ACID 事务、明确状态机、审批职责分离、审计留痕的实体放 MySQL
-- 高频临时状态（在线/未读/令牌/幂等）放 Redis，见 database/nosql-design.md
-- ============================================================

-- 邀请激活：组长/管理员邀请成员，或平台开通团队后的激活邀请
-- 接受邀请时同一事务：写 tenant_member + 递增 seat_used + 置本表 ACCEPTED
CREATE TABLE tenant_invite (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    email        varchar(128)    NOT NULL COMMENT '被邀请邮箱',
    user_name    varchar(64)              DEFAULT NULL COMMENT '预填姓名',
    team_role    varchar(32)     NOT NULL DEFAULT 'MEMBER' COMMENT '预授团队身份 OWNER/ADMIN/MEMBER',
    invite_code  varchar(64)     NOT NULL COMMENT '邀请码，链接携带，唯一',
    inviter_id   bigint unsigned NOT NULL COMMENT '邀请人（组长/管理员）',
    source       varchar(16)     NOT NULL DEFAULT 'TEAM' COMMENT 'TEAM 团队邀请 / PLATFORM 开通激活',
    status       varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACCEPTED/EXPIRED/REVOKED',
    expire_time  datetime        NOT NULL COMMENT '过期时间，默认 7 天，重发会刷新',
    accepted_time datetime                DEFAULT NULL COMMENT '接受时间',
    accept_member_id bigint unsigned      DEFAULT NULL COMMENT '接受后生成的成员ID',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_invite_code (invite_code),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='成员邀请与激活';

-- 任务延期申请：负责人申请、审批人不能是自己
-- 通过时同一事务：更新 task.due_date + 本表 APPROVED + 写 task_event + 发通知
CREATE TABLE task_delay_apply (
    id               bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id        bigint          NOT NULL COMMENT '租户',
    apply_no         varchar(64)     NOT NULL COMMENT '申请单号',
    task_id          bigint unsigned NOT NULL COMMENT '任务',
    applicant_id     bigint unsigned NOT NULL COMMENT '申请人，必须是任务负责人',
    original_due     date            NOT NULL COMMENT '原截止时间',
    new_due          date            NOT NULL COMMENT '申请截止时间',
    delay_days       int             NOT NULL COMMENT '延期天数，服务端重算，单次≤7、累计≤2次',
    apply_times      int             NOT NULL DEFAULT 1 COMMENT '该任务第几次申请，累计≤2',
    reason           varchar(512)    NOT NULL COMMENT '延期原因，必填',
    remedy_plan      varchar(512)             DEFAULT NULL COMMENT '逾期补救计划，已逾期时必填',
    approver_id      bigint unsigned          DEFAULT NULL COMMENT '审批人，申请人=负责人时由管理员/组长审批',
    status           varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    reject_reason    varchar(255)             DEFAULT NULL COMMENT '驳回原因，必填',
    applied_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approved_time    datetime                 DEFAULT NULL COMMENT '审批时间',
    create_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    KEY idx_task (task_id),
    KEY idx_tenant_status (tenant_id, status),
    CONSTRAINT chk_delay_separation CHECK (approver_id IS NULL OR approver_id <> applicant_id),
    CONSTRAINT chk_delay_forward CHECK (new_due > original_due)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务延期申请';

-- 客服工单：租户提交或平台代建，客服台统一处理
CREATE TABLE support_ticket (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '所属租户，平台侧工单台按此过滤',
    ticket_no      varchar(64)     NOT NULL COMMENT '工单号',
    category       varchar(32)     NOT NULL COMMENT 'ACCOUNT 账号 / BILLING 账单 / INVITE 激活 / PERMISSION 权限 / BUSINESS 业务',
    title          varchar(128)    NOT NULL COMMENT '标题',
    content        text            NOT NULL COMMENT '问题描述',
    priority       varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/URGENT',
    status         varchar(20)     NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PROCESSING/WAITING/RESOLVED/CLOSED',
    submitter_id   bigint unsigned NOT NULL COMMENT '提交人',
    submitter_type varchar(16)     NOT NULL COMMENT 'TENANT_MEMBER / PLATFORM_ADMIN',
    assignee_id    bigint unsigned          DEFAULT NULL COMMENT '处理客服，指向 platform_admin',
    need_grant     tinyint         NOT NULL DEFAULT 0 COMMENT '是否需要业务只读授权',
    resolve_time   datetime                 DEFAULT NULL COMMENT '解决时间',
    close_time     datetime                 DEFAULT NULL COMMENT '关闭时间',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_assignee (assignee_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='客服工单';

-- 工单回复：内部备注对租户不可见
CREATE TABLE support_ticket_reply (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    ticket_id    bigint unsigned NOT NULL COMMENT '工单',
    sender_id    bigint unsigned NOT NULL COMMENT '回复人',
    sender_type  varchar(16)     NOT NULL COMMENT 'TENANT_MEMBER / PLATFORM_ADMIN / SYSTEM',
    content      text            NOT NULL COMMENT '回复内容',
    is_internal  tinyint         NOT NULL DEFAULT 0 COMMENT '1 仅客服可见的内部备注',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_ticket (ticket_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='工单回复';

-- 客服业务只读授权：由租户组长/管理员授予，≤24h 自动失效，全程写审计
-- grantee 是平台客服，granter 是租户管理员；跨两个域故两张表都保留引用
CREATE TABLE support_grant (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '被授权的租户',
    ticket_id     bigint unsigned          DEFAULT NULL COMMENT '关联工单，可空',
    grantee_id    bigint unsigned NOT NULL COMMENT '被授权客服，指向 platform_admin',
    granter_id    bigint unsigned NOT NULL COMMENT '授权人，指向 tenant_member（OWNER/ADMIN）',
    scope         varchar(64)     NOT NULL COMMENT '授权范围，如 task:read,project:read；不含写权限',
    reason        varchar(255)    NOT NULL COMMENT '授权原因',
    effective_from datetime       NOT NULL COMMENT '生效时间',
    effective_to  datetime        NOT NULL COMMENT '失效时间，与生效间隔≤24h',
    status        varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/EXPIRED/REVOKED',
    revoke_time   datetime                 DEFAULT NULL COMMENT '提前撤销时间',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_grantee (grantee_id),
    CONSTRAINT chk_grant_window CHECK (effective_to > effective_from)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='客服业务只读授权';

-- 附件元数据：二进制放对象存储（OSS/MinIO），本表只存 key 与业务归属
CREATE TABLE attachment (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    biz_type     varchar(32)     NOT NULL COMMENT 'TASK / TASK_COMMENT / SUPPORT_TICKET / PROJECT',
    biz_id       bigint unsigned NOT NULL COMMENT '业务对象ID',
    file_name    varchar(200)    NOT NULL COMMENT '原始文件名',
    object_key   varchar(255)    NOT NULL COMMENT '对象存储 key，如 tenant/1/task/9/uuid.png',
    file_size    bigint          NOT NULL DEFAULT 0 COMMENT '字节数',
    mime_type    varchar(96)              DEFAULT NULL COMMENT 'MIME 类型',
    uploader_id  bigint unsigned NOT NULL COMMENT '上传人',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_biz (tenant_id, biz_type, biz_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='附件元数据';

-- 任务事件流：任务状态/负责人/截止日变更的时间线，用于详情与考核追溯
-- 高频写入但字段稳定、需与任务同库事务，故留关系型；冷归档可同步 ES
CREATE TABLE task_event (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    task_id      bigint unsigned NOT NULL COMMENT '任务',
    event_type   varchar(40)     NOT NULL COMMENT 'CREATE/ASSIGN/SUBMIT/VERIFY/REJECT/REOPEN/DELAY/COMMENT',
    operator_id  bigint unsigned NOT NULL COMMENT '操作人',
    before_value varchar(255)             DEFAULT NULL COMMENT '变更前摘要',
    after_value  varchar(255)             DEFAULT NULL COMMENT '变更后摘要',
    detail       varchar(512)             DEFAULT NULL COMMENT '说明，如退回原因/延期天数',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_task_time (task_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务事件流';
