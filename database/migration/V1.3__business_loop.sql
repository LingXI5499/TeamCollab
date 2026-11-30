-- ============================================================
-- TeamCollab V1.3 业务闭环迁移（草案）
-- 依据：docs/v1.3/04-data-model.md
-- 原则：只增不删；旧表/旧字段保留一个版本；先迁移后切换代码。
-- 适用：MySQL 8.0.16+（CHECK 约束）、InnoDB、utf8mb4。
-- 注意：
--   1) 本脚本是一次性迁移，不要重复执行；Flyway 版本号 V1.3。
--   2) 带 [PRECHECK] 的唯一键，执行前先清理重复数据，否则会失败。
--   3) 旧库执行前请备份；空库执行前先跑 database/schema/01-05。
-- ============================================================

SET NAMES utf8mb4;

-- ============================================================
-- 01 身份与租户
-- ============================================================

-- 全局账号：一个自然人一个账号，可加入多个租户
CREATE TABLE sys_user (
    id                  bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    email               varchar(128)    NOT NULL COMMENT '登录邮箱，全局唯一',
    phone               varchar(32)              DEFAULT NULL COMMENT '手机号',
    password_hash       varchar(100)    NOT NULL COMMENT 'BCrypt 密码',
    real_name           varchar(64)     NOT NULL COMMENT '姓名',
    avatar_url          varchar(255)             DEFAULT NULL COMMENT '头像',
    two_factor_secret   varchar(128)             DEFAULT NULL COMMENT 'TOTP 密钥，加密存储',
    two_factor_enabled  tinyint         NOT NULL DEFAULT 0 COMMENT '1 已开启 2FA',
    status              tinyint         NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用 2 锁定',
    last_login_at       datetime                 DEFAULT NULL COMMENT '最近登录',
    create_time         datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time         datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    is_deleted          tinyint         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_email (email),
    KEY idx_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='全局用户账号';

-- 成员关系关联全局账号；user_id 先可空，回填后加唯一键
ALTER TABLE tenant_member
    ADD COLUMN user_id   bigint unsigned DEFAULT NULL COMMENT '全局用户，回填后非空' AFTER tenant_id,
    ADD COLUMN joined_at datetime        DEFAULT NULL COMMENT '加入时间' AFTER seat_status,
    ADD KEY idx_member_user (user_id);

-- [PRECHECK] 回填 user_id 后再执行：
-- ALTER TABLE tenant_member ADD UNIQUE KEY uk_tenant_user (tenant_id, user_id);

-- 开通申请：自助/客服代建/审批
CREATE TABLE tenant_apply (
    id             bigint unsigned NOT NULL AUTO_INCREMENT,
    apply_no       varchar(64)     NOT NULL COMMENT '申请单号',
    tenant_id      bigint                   DEFAULT NULL COMMENT '开通后写入',
    team_name      varchar(64)     NOT NULL COMMENT '团队名称',
    industry       varchar(32)              DEFAULT NULL,
    owner_name     varchar(64)     NOT NULL COMMENT '所有者姓名',
    owner_email    varchar(128)    NOT NULL COMMENT '所有者邮箱',
    plan_code      varchar(32)     NOT NULL COMMENT '申请套餐',
    seat_count     int             NOT NULL DEFAULT 10 COMMENT '申请席位',
    source         varchar(16)     NOT NULL DEFAULT 'SELF' COMMENT 'SELF 自助 / SUPPORT 代建',
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    applicant_id   bigint unsigned          DEFAULT NULL COMMENT '申请人（平台账号或全局用户）',
    reviewer_id    bigint unsigned          DEFAULT NULL COMMENT '审批人（平台账号）',
    reject_reason  varchar(255)             DEFAULT NULL,
    apply_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    review_time    datetime                 DEFAULT NULL,
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    KEY idx_status_time (status, apply_time),
    KEY idx_owner_email (owner_email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户开通申请';

-- 登录日志（登录/失败/2FA/锁定）
CREATE TABLE login_log (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    user_id     bigint unsigned          DEFAULT NULL,
    tenant_id   bigint                   DEFAULT NULL,
    login_type  varchar(24)     NOT NULL DEFAULT 'PASSWORD' COMMENT 'PASSWORD/WECHAT/EMAIL_CODE/SSO',
    result      varchar(16)     NOT NULL COMMENT 'SUCCESS/FAIL/LOCKED/2FA_REQUIRED',
    ip          varchar(64)              DEFAULT NULL,
    user_agent  varchar(255)             DEFAULT NULL,
    fail_reason varchar(128)             DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_time (user_id, create_time),
    KEY idx_tenant_time (tenant_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='登录日志';

-- 租户新增生命周期/计费/展示字段；旧 status/lifecycle 保留兼容
ALTER TABLE tenant
    ADD COLUMN timezone          varchar(64)  NOT NULL DEFAULT 'Asia/Shanghai' COMMENT 'IANA 时区',
    ADD COLUMN logo_url          varchar(255)          DEFAULT NULL COMMENT '团队 Logo',
    ADD COLUMN company_size      varchar(16)           DEFAULT NULL COMMENT '1-10/11-20/21-50/50+',
    ADD COLUMN billing_status    varchar(16)  NOT NULL DEFAULT 'TRIAL' COMMENT 'TRIAL/ACTIVE/PAST_DUE/SUSPENDED/CANCELLED',
    ADD COLUMN period_start      date                  DEFAULT NULL COMMENT '当前服务期开始',
    ADD COLUMN period_end        date                  DEFAULT NULL COMMENT '当前服务期结束',
    ADD COLUMN lifecycle_stage   varchar(24)  NOT NULL DEFAULT 'PROVISIONED' COMMENT 'APPLIED/PROVISIONED/ACTIVATED/INITIALIZED/ACTIVE/CLOSED',
    ADD COLUMN activated_at      datetime              DEFAULT NULL,
    ADD COLUMN initialized_at    datetime              DEFAULT NULL,
    ADD COLUMN first_project_at  datetime              DEFAULT NULL,
    ADD COLUMN closed_at         datetime              DEFAULT NULL,
    ADD KEY idx_billing_status (billing_status),
    ADD KEY idx_lifecycle_stage (lifecycle_stage);

-- 邀请关联全局用户
ALTER TABLE tenant_invite
    ADD COLUMN user_id          bigint unsigned DEFAULT NULL COMMENT '受邀人全局用户，可空' AFTER tenant_id,
    ADD COLUMN accepted_user_id bigint unsigned DEFAULT NULL COMMENT '接受后的全局用户' AFTER accept_member_id;

-- ============================================================
-- 02 权限目录、角色模板、菜单、项目成员
-- ============================================================

-- 唯一权限目录：平台/租户/项目三 scope
CREATE TABLE permission (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    perm_code   varchar(96)     NOT NULL COMMENT '如 platform:tenant:create / team:member:invite / project:task:verify',
    perm_name   varchar(64)     NOT NULL,
    scope       varchar(16)     NOT NULL COMMENT 'PLATFORM/TENANT/PROJECT',
    perm_type   varchar(16)     NOT NULL COMMENT 'MENU/BUTTON/API',
    perm_group  varchar(32)     NOT NULL COMMENT 'tenant/project/task/plan/billing/rbac/support/audit',
    status      tinyint         NOT NULL DEFAULT 1,
    remark      varchar(255)             DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (perm_code),
    KEY idx_scope_group (scope, perm_group)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='统一权限目录';

-- 平台角色治理模板：版本化，JSON 存权限/菜单编码
CREATE TABLE role_template (
    id            bigint unsigned NOT NULL AUTO_INCREMENT,
    role_code     varchar(64)     NOT NULL COMMENT 'PROJECT_LEAD/PROJECT_MEMBER/PROJECT_VIEWER/...',
    role_name     varchar(64)     NOT NULL,
    version       int             NOT NULL DEFAULT 1,
    scope         varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT 'PROJECT/TENANT',
    permissions_json json         NOT NULL COMMENT '权限码数组',
    menus_json    json                     DEFAULT NULL COMMENT '菜单码数组',
    data_scope    varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT 'PROJECT/SELF',
    publish_status varchar(16)    NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/VALIDATING/PUBLISHED/DEPRECATED',
    description   varchar(255)             DEFAULT NULL,
    published_by  bigint unsigned          DEFAULT NULL,
    published_at  datetime                 DEFAULT NULL,
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_version (role_code, version),
    KEY idx_scope_status (scope, publish_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色治理模板';

-- 租户角色模板库：跨项目复用，受套餐 custom_role_limit
CREATE TABLE tenant_role_template (
    id                     bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id              bigint          NOT NULL,
    role_code              varchar(64)     NOT NULL,
    role_name              varchar(64)     NOT NULL,
    version                int             NOT NULL DEFAULT 1,
    source_role_template_id bigint unsigned         DEFAULT NULL,
    permissions_json       json            NOT NULL,
    menus_json             json                     DEFAULT NULL,
    data_scope             varchar(16)     NOT NULL DEFAULT 'PROJECT',
    status                 varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    create_time            datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time            datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_role_version (tenant_id, role_code, version),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户角色模板库';

-- 团队菜单目录：解决“团队菜单 8 项 vs 实际 15 页”
CREATE TABLE tenant_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id   bigint          NOT NULL,
    parent_id   bigint unsigned NOT NULL DEFAULT 0,
    menu_code   varchar(64)     NOT NULL COMMENT '如 team:workbench / team:billing',
    menu_name   varchar(64)     NOT NULL,
    route_path  varchar(128)    NOT NULL,
    perm_code   varchar(96)              DEFAULT NULL,
    sort_no     int             NOT NULL DEFAULT 100,
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '租户当前可见性',
    default_visible tinyint     NOT NULL DEFAULT 1 COMMENT '模板默认可见性',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_menu (tenant_id, menu_code),
    KEY idx_tenant_sort (tenant_id, sort_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='团队菜单目录';

-- 项目成员实体：加入/退出/无角色状态
CREATE TABLE project_member (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id   bigint          NOT NULL,
    project_id  bigint unsigned NOT NULL,
    member_id   bigint unsigned NOT NULL,
    join_status varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/LEFT',
    joined_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    left_at     datetime                 DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_member (project_id, member_id),
    KEY idx_tenant_member (tenant_id, member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目成员';

-- 项目模板：内容/发布/版本
ALTER TABLE project_template
    ADD COLUMN content_json          json          DEFAULT NULL COMMENT '结构模板内容，见 05-template.schema.json',
    ADD COLUMN publish_status        varchar(16)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/VALIDATING/PUBLISHED/DEPRECATED',
    ADD COLUMN plan_scope            json          DEFAULT NULL COMMENT '可用套餐数组',
    ADD COLUMN content_hash          char(64)      DEFAULT NULL COMMENT '发布内容哈希',
    ADD COLUMN published_by          bigint unsigned        DEFAULT NULL,
    ADD COLUMN published_at          datetime               DEFAULT NULL,
    ADD COLUMN changelog             varchar(1000)          DEFAULT NULL,
    ADD COLUMN source_version        int           NOT NULL DEFAULT 0 COMMENT '从哪个版本克隆',
    ADD COLUMN default_role_template_code varchar(64) DEFAULT NULL COMMENT '默认角色模板编码',
    ADD KEY idx_publish_status (publish_status);

-- 项目角色：来源模板/裁剪标记
ALTER TABLE project_role
    ADD COLUMN source_role_template_id bigint unsigned DEFAULT NULL,
    ADD COLUMN source_role_code        varchar(64)     DEFAULT NULL,
    ADD COLUMN template_version        int             NOT NULL DEFAULT 1,
    ADD COLUMN is_customized           tinyint         NOT NULL DEFAULT 0;

-- 项目角色权限：引用全局 perm_code；permission_id 保留兼容
ALTER TABLE project_role_permission
    ADD COLUMN perm_code varchar(96) DEFAULT NULL COMMENT '全局权限码，回填后非空' AFTER project_id,
    MODIFY COLUMN permission_id bigint unsigned DEFAULT NULL COMMENT '旧字段，逐步废弃',
    ADD KEY idx_role_perm_code (perm_code);

-- [PRECHECK] 回填 perm_code 后再执行：
-- ALTER TABLE project_role_permission ADD UNIQUE KEY uk_role_perm_code (role_id, perm_code);

-- 项目菜单：编码/来源/裁剪
ALTER TABLE project_menu
    ADD COLUMN menu_code          varchar(64) DEFAULT NULL COMMENT '全局菜单码' AFTER project_id,
    ADD COLUMN source_template_id bigint unsigned DEFAULT NULL,
    ADD COLUMN is_customized      tinyint     NOT NULL DEFAULT 0,
    ADD KEY idx_project_menu_code (project_id, menu_code);

-- 项目：目标/编号/起止/双快照
ALTER TABLE project
    ADD COLUMN project_code          varchar(32)  DEFAULT NULL COMMENT 'PRJ-YYYY-XXX，租户内唯一' AFTER tenant_id,
    ADD COLUMN goal                  varchar(512) DEFAULT NULL COMMENT '项目目标 20-500 字，回填后非空',
    ADD COLUMN description           text                  DEFAULT NULL,
    ADD COLUMN start_date            date                  DEFAULT NULL,
    ADD COLUMN end_date              date                  DEFAULT NULL,
    ADD COLUMN role_policy_version   int          NOT NULL DEFAULT 1 COMMENT '角色模板版本',
    ADD COLUMN template_content_hash char(64)              DEFAULT NULL,
    ADD KEY idx_tenant_code (tenant_id, project_code);

-- ============================================================
-- 03 项目、阶段、任务、计划
-- ============================================================

-- 阶段负责人/验收
ALTER TABLE project_phase
    ADD COLUMN owner_member_id bigint unsigned DEFAULT NULL COMMENT '阶段负责人',
    ADD COLUMN accept_status   varchar(16)     NOT NULL DEFAULT 'NONE' COMMENT 'NONE/SUBMITTED/DONE/REJECTED',
    ADD COLUMN accepted_by     bigint unsigned DEFAULT NULL,
    ADD COLUMN accepted_at     datetime                 DEFAULT NULL,
    ADD KEY idx_phase_owner (owner_member_id);

-- 阶段验收单
CREATE TABLE phase_acceptance (
    id           bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id    bigint          NOT NULL,
    phase_id     bigint unsigned NOT NULL,
    applicant_id bigint unsigned NOT NULL,
    approver_id  bigint unsigned          DEFAULT NULL,
    result       varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    reason       varchar(255)             DEFAULT NULL,
    applied_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at  datetime                 DEFAULT NULL,
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_phase_applicant (phase_id, applicant_id),
    KEY idx_tenant_result (tenant_id, result)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='阶段验收单';

-- 任务：工时/阻塞/完成时间/标签
ALTER TABLE task
    ADD COLUMN estimate_hours decimal(6, 2) DEFAULT NULL COMMENT '预估工时',
    ADD COLUMN actual_hours   decimal(6, 2) DEFAULT NULL COMMENT '实际工时',
    ADD COLUMN blocked_reason varchar(255)  DEFAULT NULL,
    ADD COLUMN blocked_at     datetime      DEFAULT NULL,
    ADD COLUMN completed_at   datetime      DEFAULT NULL,
    ADD COLUMN labels         varchar(255)  DEFAULT NULL COMMENT '逗号分隔标签',
    MODIFY COLUMN status varchar(24) NOT NULL DEFAULT 'TODO' COMMENT 'TODO/DOING/BLOCKED/SUBMITTED/DONE/REJECTED/REOPENED',
    ADD KEY idx_project_assignee_status (project_id, assignee_id, status);

-- 周计划工时
ALTER TABLE week_plan
    ADD COLUMN planned_hours  decimal(8, 2) NOT NULL DEFAULT 0 COMMENT '本周计划工时',
    ADD COLUMN capacity_hours decimal(8, 2) NOT NULL DEFAULT 40 COMMENT '成员周容量';

-- 日计划工时/状态；唯一键需先清理重复
ALTER TABLE daily_plan
    ADD COLUMN planned_hours decimal(6, 2) NOT NULL DEFAULT 0 COMMENT '计划工时',
    ADD COLUMN actual_hours  decimal(6, 2) NOT NULL DEFAULT 0 COMMENT '实际工时',
    ADD COLUMN status        varchar(16)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/LOCKED',
    ADD KEY idx_member_date_v13 (member_id, plan_date);

-- [PRECHECK] 若 daily_plan 有 (member_id, plan_date) 重复，先保留最新一条，再执行：
-- ALTER TABLE daily_plan ADD UNIQUE KEY uk_member_date (member_id, plan_date);

-- 通知渠道/发送状态
ALTER TABLE notification
    ADD COLUMN channel      varchar(16)  NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP/EMAIL/SMS/WECHAT',
    ADD COLUMN template_code varchar(64)           DEFAULT NULL,
    ADD COLUMN send_status  varchar(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED/READ',
    ADD COLUMN sent_at      datetime               DEFAULT NULL,
    ADD COLUMN retry_count  int          NOT NULL DEFAULT 0,
    ADD COLUMN link_url     varchar(255)           DEFAULT NULL,
    ADD KEY idx_send_status (send_status, create_time);

-- ============================================================
-- 04 套餐、订阅、订单、支付、退款、发票、券、对账
-- ============================================================

-- 套餐：席位单价/功能权益/版本
ALTER TABLE package_plan
    ADD COLUMN seat_price    decimal(10, 2) NOT NULL DEFAULT 0 COMMENT '超出席位单价/席/月',
    ADD COLUMN feature_json  json                    DEFAULT NULL COMMENT '功能开关/配额',
    ADD COLUMN plan_version  int            NOT NULL DEFAULT 1,
    ADD COLUMN trial_days    int            NOT NULL DEFAULT 0,
    ADD COLUMN storage_gb    int            NOT NULL DEFAULT 1,
    ADD COLUMN api_limit     int            NOT NULL DEFAULT 0 COMMENT '0 不限',
    ADD COLUMN effective_from date                  DEFAULT NULL,
    ADD COLUMN effective_to   date                  DEFAULT NULL,
    ADD KEY idx_plan_status (status, plan_code);

-- 订阅权益快照：append-only，seq 唯一
CREATE TABLE tenant_subscription (
    id             bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id      bigint          NOT NULL,
    seq            int             NOT NULL COMMENT '快照序号，从 1 递增',
    prev_id        bigint unsigned          DEFAULT NULL COMMENT '上一条快照',
    plan_code      varchar(32)     NOT NULL,
    plan_version   int             NOT NULL DEFAULT 1,
    seat_limit     int             NOT NULL,
    project_limit  int             NOT NULL,
    feature_json   json                     DEFAULT NULL,
    period_start   date            NOT NULL,
    period_end     date            NOT NULL,
    status         varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/SUPERSEDED/REVOKED',
    source_order_no varchar(64)             DEFAULT NULL,
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_seq (tenant_id, seq),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户订阅权益快照';

-- 月度用量
CREATE TABLE tenant_usage_snapshot (
    id           bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id    bigint          NOT NULL,
    stat_month   char(7)         NOT NULL COMMENT 'YYYY-MM',
    seat_used    int             NOT NULL DEFAULT 0,
    project_count int            NOT NULL DEFAULT 0,
    storage_mb   bigint          NOT NULL DEFAULT 0,
    api_calls    bigint          NOT NULL DEFAULT 0,
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_month (tenant_id, stat_month)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户月度用量快照';

-- 平台成本
CREATE TABLE platform_cost_record (
    id             bigint unsigned NOT NULL AUTO_INCREMENT,
    cost_no        varchar(64)     NOT NULL,
    cost_type      varchar(32)     NOT NULL COMMENT 'PAYMENT_FEE/CLOUD/STORAGE/SMS/THIRD_PARTY/PAYROLL/MARKETING/ADMIN',
    cost_name      varchar(128)    NOT NULL,
    amount         decimal(12, 2)  NOT NULL,
    period         char(7)         NOT NULL COMMENT 'YYYY-MM',
    allocation_rule varchar(64)             DEFAULT NULL COMMENT '按席位/项目/固定分摊',
    tenant_id      bigint                   DEFAULT NULL COMMENT '可归集到租户',
    created_by     bigint unsigned          DEFAULT NULL,
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cost_no (cost_no),
    KEY idx_period_type (period, cost_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台成本记录';

-- 订单：账期/版本/券/授予状态/幂等
ALTER TABLE subscription_order
    ADD COLUMN billing_months    int            NOT NULL DEFAULT 1 COMMENT '账期月数',
    ADD COLUMN plan_version      int            NOT NULL DEFAULT 1,
    ADD COLUMN seat_unit_price   decimal(10, 2) NOT NULL DEFAULT 0,
    ADD COLUMN extra_seat_count  int            NOT NULL DEFAULT 0,
    ADD COLUMN coupon_id         bigint unsigned         DEFAULT NULL,
    ADD COLUMN currency          char(3)        NOT NULL DEFAULT 'CNY',
    ADD COLUMN tax_amount        decimal(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN grant_status      varchar(16)    NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/GRANTED/RETRY/FAILED',
    ADD COLUMN grant_retry       int            NOT NULL DEFAULT 0,
    ADD COLUMN idempotency_key   varchar(96)             DEFAULT NULL,
    ADD COLUMN auto_renew        tinyint        NOT NULL DEFAULT 0,
    ADD UNIQUE KEY uk_idem (idempotency_key),
    ADD KEY idx_tenant_type_status (tenant_id, order_type, status);

-- 订单事件时间线
CREATE TABLE order_event (
    id            bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id     bigint                   DEFAULT NULL,
    order_no      varchar(64)     NOT NULL,
    event_type    varchar(40)     NOT NULL COMMENT 'CREATE/PAY_INIT/PAY_SUCCESS/GRANT/EFFECTIVE/REFUND/CLOSE',
    from_status   varchar(24)              DEFAULT NULL,
    to_status     varchar(24)              DEFAULT NULL,
    operator_type varchar(16)     NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/PLATFORM_ADMIN/TENANT_MEMBER/CHANNEL',
    operator_id   bigint unsigned          DEFAULT NULL,
    payload       json                     DEFAULT NULL,
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order_time (order_no, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单事件时间线';

-- 支付回调：金额/处理态
ALTER TABLE payment_notify
    ADD COLUMN amount       decimal(12, 2) DEFAULT NULL,
    ADD COLUMN currency     char(3)        NOT NULL DEFAULT 'CNY',
    ADD COLUMN processed    tinyint        NOT NULL DEFAULT 0,
    ADD COLUMN fail_reason  varchar(255)            DEFAULT NULL,
    ADD COLUMN processed_at datetime                DEFAULT NULL,
    ADD KEY idx_processed (processed, create_time);

-- 退款：快照/发票/原因/重试；同单进行中唯一
ALTER TABLE refund_order
    ADD COLUMN subscription_id bigint unsigned DEFAULT NULL COMMENT '退款前权益快照',
    ADD COLUMN invoice_id      bigint unsigned DEFAULT NULL COMMENT '需红冲的发票',
    ADD COLUMN reason_code     varchar(32)             DEFAULT NULL COMMENT 'DUPLICATE/CANCEL/SERVICE/OTHER',
    ADD COLUMN evidence        varchar(512)            DEFAULT NULL COMMENT '凭证 URL/说明',
    ADD COLUMN retry_count     int             NOT NULL DEFAULT 0,
    ADD COLUMN version         int             NOT NULL DEFAULT 0,
    ADD COLUMN active_slot     tinyint GENERATED ALWAYS AS (
        CASE WHEN status IN ('APPLIED','REVIEWING','APPROVED','REFUNDING') THEN 1 ELSE NULL END
    ) VIRTUAL COMMENT '进行中退款唯一槽',
    ADD UNIQUE KEY uk_order_active (order_no, active_slot),
    ADD CONSTRAINT chk_refund_review_approve CHECK (
        reviewer_id IS NULL OR approver_id IS NULL OR reviewer_id <> approver_id
    );

-- 退款事件
CREATE TABLE refund_event (
    id            bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id     bigint                   DEFAULT NULL,
    refund_no     varchar(64)     NOT NULL,
    event_type    varchar(40)     NOT NULL COMMENT 'APPLY/REVIEW/APPROVE/REJECT/REFUND/FAIL/RETRY',
    from_status   varchar(24)              DEFAULT NULL,
    to_status     varchar(24)              DEFAULT NULL,
    operator_type varchar(16)     NOT NULL DEFAULT 'SYSTEM',
    operator_id   bigint unsigned          DEFAULT NULL,
    payload       json                     DEFAULT NULL,
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_refund_time (refund_no, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款事件时间线';

-- 发票：号码/红冲/税率/PDF
ALTER TABLE invoice
    ADD COLUMN invoice_no        varchar(64)  DEFAULT NULL COMMENT '发票号，唯一',
    ADD COLUMN red_of_invoice_id bigint unsigned DEFAULT NULL COMMENT '红冲的原发票',
    ADD COLUMN tax_rate          decimal(5, 2) NOT NULL DEFAULT 0,
    ADD COLUMN tax_amount        decimal(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN pdf_key           varchar(255) DEFAULT NULL,
    ADD COLUMN applicant_id      bigint unsigned DEFAULT NULL,
    MODIFY COLUMN status varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ISSUED/RED/VOID/REJECTED',
    ADD UNIQUE KEY uk_invoice_no (invoice_no),
    ADD KEY idx_red_of (red_of_invoice_id);

-- 优惠券
CREATE TABLE coupon (
    id            bigint unsigned NOT NULL AUTO_INCREMENT,
    code          varchar(32)     NOT NULL,
    coupon_type   varchar(16)     NOT NULL COMMENT 'AMOUNT/PERCENT',
    discount_value decimal(10, 2) NOT NULL COMMENT '面额或折扣',
    min_amount    decimal(12, 2)  NOT NULL DEFAULT 0,
    max_discount  decimal(12, 2)           DEFAULT NULL,
    applies_to    json                     DEFAULT NULL COMMENT '适用套餐数组',
    quota         int             NOT NULL DEFAULT 0 COMMENT '0 不限',
    used          int             NOT NULL DEFAULT 0,
    start_time    datetime        NOT NULL,
    end_time      datetime        NOT NULL,
    status        varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED/EXPIRED',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_code (code),
    KEY idx_status_time (status, start_time, end_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='优惠券定义';

-- 券核销：锁定/使用/释放
CREATE TABLE coupon_redemption (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    coupon_id   bigint unsigned NOT NULL,
    tenant_id   bigint          NOT NULL,
    order_no    varchar(64)     NOT NULL,
    status      varchar(16)     NOT NULL DEFAULT 'LOCKED' COMMENT 'LOCKED/USED/RELEASED',
    locked_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at     datetime                 DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_order (coupon_id, order_no),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='优惠券核销';

-- 渠道账单与对账差异
CREATE TABLE channel_bill (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    channel     varchar(32)     NOT NULL,
    trade_no    varchar(96)     NOT NULL,
    bill_type   varchar(16)     NOT NULL COMMENT 'PAY/REFUND',
    amount      decimal(12, 2)  NOT NULL,
    fee         decimal(12, 2)  NOT NULL DEFAULT 0,
    bill_time   datetime        NOT NULL,
    raw_body    text                     DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade_type (channel, trade_no, bill_type),
    KEY idx_bill_time (bill_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='渠道账单';

CREATE TABLE recon_diff (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    diff_no     varchar(64)     NOT NULL,
    channel     varchar(32)              DEFAULT NULL,
    trade_no    varchar(96)              DEFAULT NULL,
    order_no    varchar(64)              DEFAULT NULL,
    diff_type   varchar(24)     NOT NULL COMMENT 'AMOUNT_MISMATCH/MISSING_ORDER/MISSING_BILL/FEE_DIFF',
    amount      decimal(12, 2)  NOT NULL DEFAULT 0,
    status      varchar(16)     NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/RESOLVED/IGNORED',
    resolved_by bigint unsigned          DEFAULT NULL,
    resolved_at datetime                 DEFAULT NULL,
    remark      varchar(512)             DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_diff_no (diff_no),
    KEY idx_status (status),
    KEY idx_order (order_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='对账差异池';

-- ============================================================
-- 05 工单、授权、审计、outbox
-- ============================================================

-- 工单 SLA/回访/关联订单
ALTER TABLE support_ticket
    ADD COLUMN first_response_at datetime        DEFAULT NULL,
    ADD COLUMN resolve_due_at    datetime        DEFAULT NULL,
    ADD COLUMN sla_status        varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/AT_RISK/OVERDUE',
    ADD COLUMN csat              tinyint         DEFAULT NULL COMMENT '1-5',
    ADD COLUMN related_order_no  varchar(64)     DEFAULT NULL,
    ADD COLUMN escalated_to      bigint unsigned DEFAULT NULL,
    ADD COLUMN closed_by         bigint unsigned DEFAULT NULL,
    ADD KEY idx_sla (sla_status, resolve_due_at);

-- 授权审批状态
ALTER TABLE support_grant
    ADD COLUMN request_status varchar(16) NOT NULL DEFAULT 'REQUESTED' COMMENT 'REQUESTED/APPROVED/REJECTED/ACTIVE/EXPIRED/REVOKED',
    ADD COLUMN requested_by   bigint unsigned DEFAULT NULL,
    ADD COLUMN approved_by    bigint unsigned DEFAULT NULL,
    ADD COLUMN approved_at    datetime      DEFAULT NULL,
    ADD COLUMN reject_reason  varchar(255)  DEFAULT NULL,
    ADD KEY idx_request_status (request_status, effective_to);

-- 操作/审计/登录一本账
CREATE TABLE operation_log (
    id          bigint unsigned NOT NULL AUTO_INCREMENT,
    log_type    varchar(16)     NOT NULL COMMENT 'OPERATION/AUDIT/LOGIN/SECURITY',
    tenant_id   bigint                   DEFAULT NULL,
    actor_type  varchar(16)     NOT NULL COMMENT 'PLATFORM_ADMIN/TENANT_MEMBER/SYSTEM/CHANNEL',
    actor_id    bigint unsigned          DEFAULT NULL,
    action      varchar(64)     NOT NULL COMMENT 'TENANT_CREATE/ORDER_PAID/ROLE_ASSIGN/ACCESS_DENIED',
    object_type varchar(32)              DEFAULT NULL,
    object_id   bigint unsigned          DEFAULT NULL,
    before_json json                     DEFAULT NULL,
    after_json  json                     DEFAULT NULL,
    result      varchar(16)     NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAIL/DENIED',
    ip          varchar(64)              DEFAULT NULL,
    trace_id    varchar(64)              DEFAULT NULL,
    remark      varchar(512)             DEFAULT NULL,
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_tenant_time (tenant_id, create_time),
    KEY idx_actor_time (actor_type, actor_id, create_time),
    KEY idx_action (action, create_time),
    KEY idx_trace (trace_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='操作/审计/登录一本账（只追加）';

-- 兼容旧代码的只读视图
CREATE OR REPLACE VIEW platform_audit_log AS
SELECT id,
       tenant_id,
       actor_id   AS admin_id,
       action,
       object_type,
       object_id,
       result,
       ip,
       trace_id,
       create_time
FROM operation_log
WHERE actor_type = 'PLATFORM_ADMIN';

-- MQ outbox（本地事务 + 定时投递）
CREATE TABLE outbox_event (
    id             bigint unsigned NOT NULL AUTO_INCREMENT,
    tenant_id      bigint                   DEFAULT NULL,
    aggregate_type varchar(32)     NOT NULL,
    aggregate_id   varchar(64)     NOT NULL,
    event_type     varchar(64)     NOT NULL,
    payload        json            NOT NULL,
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED',
    retry_count    int             NOT NULL DEFAULT 0,
    next_retry_at  datetime                 DEFAULT NULL,
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status_retry (status, next_retry_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='事务消息 outbox';

-- ============================================================
-- 06 迁移后置（人工/脚本执行）
-- ============================================================
-- 1) 回填 tenant_member.user_id 后，加唯一键：
--    ALTER TABLE tenant_member ADD UNIQUE KEY uk_tenant_user (tenant_id, user_id);
-- 2) 回填 project_role_permission.perm_code 后，加唯一键：
--    ALTER TABLE project_role_permission ADD UNIQUE KEY uk_role_perm_code (role_id, perm_code);
-- 3) 清理 daily_plan 重复后，加唯一键：
--    ALTER TABLE daily_plan ADD UNIQUE KEY uk_member_date (member_id, plan_date);
-- 4) 回填 project.goal/project_code 后，改为非空：
--    ALTER TABLE project MODIFY COLUMN project_code varchar(32) NOT NULL,
--                        MODIFY COLUMN goal varchar(512) NOT NULL;
-- 5) 回填 tenant_subscription 初始快照（每租户 seq=1）。
-- 6) 执行 database/init/03-seed-permissions-v1.3.sql。
