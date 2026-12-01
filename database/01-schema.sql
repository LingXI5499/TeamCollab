-- ============================================================================
-- TeamCollab · 数据库初始化（唯一建表脚本）
-- ----------------------------------------------------------------------------
-- 版本      V1.3-final
-- 数据库    MySQL 8.0.16+ / InnoDB / utf8mb4（CHECK 约束需 8.0.16 起生效）
-- 执行      空库执行本脚本 → 再执行 03-seed.sql
-- 校验      执行 02-verify.sql，逐项输出 PASS / FAIL
-- ----------------------------------------------------------------------------
-- 设计约定
--   1) 六模块：A 身份与账号 / B 权限与 RBAC / C 项目与执行 / D 商业化 /
--              E 客服与协作 / F 治理与基础设施
--   2) RBAC 三域独立：平台域(platform_*) / 租户域(tenant_*) / 项目域(project_*)
--      每域都有 主体-角色-权限-菜单 四件套，权限码统一登记在 permission 表。
--   3) 数据隔离：除平台域外，所有业务表第一列后必有 tenant_id，拦截器按此强制注入。
--   4) 逻辑外键：表间不建物理外键（便于分库与软删），一致性由应用层保证；
--      02-verify.sql 提供孤儿数据检查。
--   5) 逻辑删除：主数据表带 is_deleted，关联表与流水表不删只追加。
--   6) 金额单位：decimal(12,2)，币种 CNY；金额一律服务端重算，前端只做展示。
--   7) 时间统一 datetime（应用层按租户 timezone 展示），日期用 date。
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS teamcollab
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE teamcollab;

-- 重建时按依赖倒序清理（只影响本库业务表，不删库）
DROP TABLE IF EXISTS notification;
DROP TABLE IF EXISTS outbox_event;
DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS attachment;
DROP TABLE IF EXISTS support_grant;
DROP TABLE IF EXISTS support_ticket_reply;
DROP TABLE IF EXISTS support_ticket;
DROP TABLE IF EXISTS platform_cost_record;
DROP TABLE IF EXISTS recon_diff;
DROP TABLE IF EXISTS channel_bill;
DROP TABLE IF EXISTS coupon_redemption;
DROP TABLE IF EXISTS coupon;
DROP TABLE IF EXISTS invoice;
DROP TABLE IF EXISTS refund_notify;
DROP TABLE IF EXISTS refund_event;
DROP TABLE IF EXISTS refund_order;
DROP TABLE IF EXISTS payment_notify;
DROP TABLE IF EXISTS order_event;
DROP TABLE IF EXISTS subscription_order;
DROP TABLE IF EXISTS tenant_usage_snapshot;
DROP TABLE IF EXISTS tenant_subscription;
DROP TABLE IF EXISTS package_plan;
DROP TABLE IF EXISTS daily_plan;
DROP TABLE IF EXISTS notification_preference;
DROP TABLE IF EXISTS notification_template;
DROP TABLE IF EXISTS export_task;
DROP TABLE IF EXISTS dunning_task;
DROP TABLE IF EXISTS tenant_offboarding;
DROP TABLE IF EXISTS project_doc_comment;
DROP TABLE IF EXISTS project_doc_version;
DROP TABLE IF EXISTS project_doc;
DROP TABLE IF EXISTS project_file_version;
DROP TABLE IF EXISTS project_file;
DROP TABLE IF EXISTS project_folder;
DROP TABLE IF EXISTS chat_read_cursor;
DROP TABLE IF EXISTS chat_message;
DROP TABLE IF EXISTS chat_channel;
DROP TABLE IF EXISTS verification_code;
DROP TABLE IF EXISTS user_session;
DROP TABLE IF EXISTS plan_item;
DROP TABLE IF EXISTS week_plan;
DROP TABLE IF EXISTS task_dependency;
DROP TABLE IF EXISTS task_delay_apply;
DROP TABLE IF EXISTS task_event;
DROP TABLE IF EXISTS task_comment;
DROP TABLE IF EXISTS task_collaborator;
DROP TABLE IF EXISTS task_condition;
DROP TABLE IF EXISTS task;
DROP TABLE IF EXISTS phase_acceptance;
DROP TABLE IF EXISTS project_phase;
DROP TABLE IF EXISTS project_member_role;
DROP TABLE IF EXISTS project_role_menu;
DROP TABLE IF EXISTS project_role_permission;
DROP TABLE IF EXISTS project_menu;
DROP TABLE IF EXISTS project_role;
DROP TABLE IF EXISTS project_member;
DROP TABLE IF EXISTS project_apply_member;
DROP TABLE IF EXISTS project_apply;
DROP TABLE IF EXISTS project;
DROP TABLE IF EXISTS project_template_role;
DROP TABLE IF EXISTS project_template;
DROP TABLE IF EXISTS tenant_role_template;
DROP TABLE IF EXISTS role_template;
DROP TABLE IF EXISTS tenant_role_menu;
DROP TABLE IF EXISTS tenant_role_permission;
DROP TABLE IF EXISTS tenant_member_role;
DROP TABLE IF EXISTS tenant_menu;
DROP TABLE IF EXISTS tenant_role;
DROP TABLE IF EXISTS platform_role_menu;
DROP TABLE IF EXISTS platform_role_permission;
DROP TABLE IF EXISTS platform_admin_role;
DROP TABLE IF EXISTS platform_menu;
DROP TABLE IF EXISTS platform_role;
DROP TABLE IF EXISTS permission;
DROP TABLE IF EXISTS login_log;
DROP TABLE IF EXISTS tenant_apply;
DROP TABLE IF EXISTS tenant_invite;
DROP TABLE IF EXISTS tenant_member;
DROP TABLE IF EXISTS tenant;
DROP TABLE IF EXISTS platform_admin;
DROP TABLE IF EXISTS sys_user;

-- ============================================================================
-- 模块 A · 身份与账号
-- ----------------------------------------------------------------------------
-- 两类登录主体，互不越权：
--   sys_user       自然人账号，登录租户端，可加入多个租户（一个邮箱一个账号）
--   platform_admin 平台侧账号，登录管理端，永不进入租户业务正文
-- 租户成员 = sys_user 在某个 tenant 下的成员关系（tenant_member）
-- ============================================================================

-- A1 全局用户：一个自然人一个账号，可加入多个租户
CREATE TABLE sys_user (
    id                 bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    email              varchar(128)    NOT NULL COMMENT '登录邮箱，全局唯一',
    phone              varchar(32)              DEFAULT NULL COMMENT '手机号',
    password_hash      varchar(100)    NOT NULL COMMENT 'BCrypt 密码，强度≥10',
    real_name          varchar(64)     NOT NULL COMMENT '姓名',
    avatar_url         varchar(255)             DEFAULT NULL COMMENT '头像地址',
    two_factor_secret  varchar(128)             DEFAULT NULL COMMENT 'TOTP 密钥，AES 加密存储',
    two_factor_enabled tinyint         NOT NULL DEFAULT 0 COMMENT '1 已开启双因子',
    email_verified_at  datetime                 DEFAULT NULL COMMENT '邮箱认证时间，空表示未认证',
    phone_verified_at  datetime                 DEFAULT NULL COMMENT '手机号认证时间，空表示未认证',
    status             tinyint         NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用 2 锁定',
    last_login_at      datetime                 DEFAULT NULL COMMENT '最近登录时间',
    create_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted         tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_email (email),
    KEY idx_phone (phone),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='全局用户账号（租户端登录主体）';

-- A2 平台账号：平台侧登录主体，与租户账号体系不互通
CREATE TABLE platform_admin (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    varchar(64)     NOT NULL COMMENT '登录名',
    password    varchar(100)    NOT NULL COMMENT 'BCrypt 密码',
    real_name   varchar(64)     NOT NULL COMMENT '姓名',
    email       varchar(128)             DEFAULT NULL COMMENT '邮箱',
    phone       varchar(32)              DEFAULT NULL COMMENT '手机号',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    last_login_at datetime               DEFAULT NULL COMMENT '最近登录时间',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_admin_email (email),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台账号（管理端登录主体）';

-- A3 租户（团队）：一个团队 = 一个租户
CREATE TABLE tenant (
    id               bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_code      varchar(32)     NOT NULL COMMENT '租户编号，如 TENANT-001',
    tenant_name      varchar(64)     NOT NULL COMMENT '团队名称',
    logo_url         varchar(255)             DEFAULT NULL COMMENT '团队 Logo',
    industry         varchar(32)              DEFAULT NULL COMMENT '行业',
    company_size     varchar(16)              DEFAULT NULL COMMENT '规模：1-10/11-20/21-50/50+',
    timezone         varchar(64)     NOT NULL DEFAULT 'Asia/Shanghai' COMMENT 'IANA 时区',
    plan_code        varchar(32)     NOT NULL DEFAULT 'STARTER' COMMENT '当前套餐（权益以 tenant_subscription 为准）',
    seat_limit       int             NOT NULL DEFAULT 3 COMMENT '席位上限',
    seat_used        int             NOT NULL DEFAULT 0 COMMENT '已用席位',
    owner_name       varchar(64)     NOT NULL COMMENT '所有者姓名（开通时记录）',
    owner_email      varchar(128)             DEFAULT NULL COMMENT '所有者邮箱',
    owner_phone      varchar(32)              DEFAULT NULL COMMENT '所有者手机',
    status           varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACTIVE/TRIAL/WARNING/SUSPENDED/CANCELLED',
    billing_status   varchar(16)     NOT NULL DEFAULT 'TRIAL' COMMENT 'TRIAL/ACTIVE/PAST_DUE/SUSPENDED/CANCELLED',
    lifecycle_stage  varchar(24)     NOT NULL DEFAULT 'PROVISIONED' COMMENT 'APPLIED/PROVISIONED/ACTIVATED/INITIALIZED/ACTIVE/CLOSED',
    trial_end        date                     DEFAULT NULL COMMENT '试用到期日',
    renew_date       date                     DEFAULT NULL COMMENT '下次续费日',
    period_start     date                     DEFAULT NULL COMMENT '当前服务期开始',
    period_end       date                     DEFAULT NULL COMMENT '当前服务期结束',
    activated_at     datetime                 DEFAULT NULL COMMENT '组长激活时间',
    initialized_at   datetime                 DEFAULT NULL COMMENT '初始化完成时间',
    first_project_at datetime                 DEFAULT NULL COMMENT '首个项目创建时间',
    closed_at        datetime                 DEFAULT NULL COMMENT '关闭时间',
    create_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted       tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (tenant_code),
    KEY idx_billing_status (billing_status),
    KEY idx_lifecycle_stage (lifecycle_stage),
    KEY idx_seat (seat_limit, seat_used)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户（团队）';

-- A4 团队成员：sys_user 在租户下的成员关系
-- team_role 是内置身份（粗粒度，供唯一约束与快速判定）；细粒度权限以 tenant_member_role 为准
CREATE TABLE tenant_member (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    user_id      bigint unsigned NOT NULL COMMENT '全局用户 sys_user',
    user_name    varchar(64)     NOT NULL COMMENT '成员姓名（租户内展示名）',
    email        varchar(128)    NOT NULL COMMENT '邮箱（与 sys_user 一致，冗余便于查询）',
    phone        varchar(32)              DEFAULT NULL COMMENT '手机号',
    dept         varchar(64)              DEFAULT NULL COMMENT '部门/职能',
    team_role    varchar(32)     NOT NULL DEFAULT 'MEMBER' COMMENT '内置身份 OWNER/ADMIN/MEMBER/VIEWER',
    seat_status  varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/INVITED/DISABLED',
    joined_at    datetime                 DEFAULT NULL COMMENT '加入时间',
    last_active  datetime                 DEFAULT NULL COMMENT '最近活跃',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    owner_slot   tinyint GENERATED ALWAYS AS (IF(team_role = 'OWNER' AND is_deleted = 0, 1, NULL)) VIRTUAL COMMENT '仅 OWNER 有值，唯一约束兜底',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_user (tenant_id, user_id),
    UNIQUE KEY uk_tenant_email (tenant_id, email),
    UNIQUE KEY uk_tenant_owner (tenant_id, owner_slot),
    KEY idx_user (user_id),
    KEY idx_tenant_status (tenant_id, seat_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='团队成员（租户内成员关系）';

-- A5 邀请与激活：团队邀请成员，或平台开通后的组长激活
CREATE TABLE tenant_invite (
    id               bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id        bigint          NOT NULL COMMENT '租户',
    user_id          bigint unsigned          DEFAULT NULL COMMENT '受邀人全局用户，注册后可回填',
    email            varchar(128)    NOT NULL COMMENT '被邀请邮箱',
    user_name        varchar(64)              DEFAULT NULL COMMENT '预填姓名',
    team_role        varchar(32)     NOT NULL DEFAULT 'MEMBER' COMMENT '预授内置身份',
    invite_code      varchar(64)     NOT NULL COMMENT '邀请码，链接携带，唯一',
    inviter_id       bigint unsigned NOT NULL COMMENT '邀请人（tenant_member，系统开通时为平台账号）',
    source           varchar(16)     NOT NULL DEFAULT 'TEAM' COMMENT 'TEAM 团队邀请 / PLATFORM 开通激活',
    status           varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACCEPTED/EXPIRED/REVOKED',
    expire_time      datetime        NOT NULL COMMENT '过期时间，默认 7 天，重发刷新',
    accepted_time    datetime                 DEFAULT NULL COMMENT '接受时间',
    accept_member_id bigint unsigned          DEFAULT NULL COMMENT '接受后生成的成员 ID',
    accepted_user_id bigint unsigned          DEFAULT NULL COMMENT '接受时的全局用户 ID',
    create_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_invite_code (invite_code),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='成员邀请与激活';

-- A6 租户开通申请：自助申请或客服代建，超管/客服审批后建租户
CREATE TABLE tenant_apply (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    apply_no      varchar(64)     NOT NULL COMMENT '申请单号',
    tenant_id     bigint                   DEFAULT NULL COMMENT '开通成功后写入',
    team_name     varchar(64)     NOT NULL COMMENT '团队名称',
    industry      varchar(32)              DEFAULT NULL COMMENT '行业',
    owner_name    varchar(64)     NOT NULL COMMENT '所有者姓名',
    owner_email   varchar(128)    NOT NULL COMMENT '所有者邮箱',
    plan_code     varchar(32)     NOT NULL COMMENT '申请套餐',
    seat_count    int             NOT NULL DEFAULT 10 COMMENT '申请席位数',
    source        varchar(16)     NOT NULL DEFAULT 'SELF' COMMENT 'SELF 自助 / SUPPORT 客服代建',
    status        varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    applicant_id  bigint unsigned          DEFAULT NULL COMMENT '申请人（平台账号或全局用户）',
    reviewer_id   bigint unsigned          DEFAULT NULL COMMENT '审批人（平台账号）',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    apply_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    review_time   datetime                 DEFAULT NULL COMMENT '审批时间',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    KEY idx_status_time (status, apply_time),
    KEY idx_owner_email (owner_email),
    CONSTRAINT chk_tenant_apply_sep CHECK (reviewer_id IS NULL OR applicant_id IS NULL OR reviewer_id <> applicant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户开通申请';

-- A7 登录日志：登录、失败、2FA、锁定，只追加
CREATE TABLE login_log (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     bigint unsigned          DEFAULT NULL COMMENT '全局用户',
    admin_id    bigint unsigned          DEFAULT NULL COMMENT '平台账号',
    tenant_id   bigint                   DEFAULT NULL COMMENT '登录时选择的租户',
    login_type  varchar(24)     NOT NULL DEFAULT 'PASSWORD' COMMENT 'PASSWORD/EMAIL_CODE/WECHAT/SSO/REFRESH',
    result      varchar(16)     NOT NULL COMMENT 'SUCCESS/FAIL/LOCKED/2FA_REQUIRED',
    ip          varchar(64)              DEFAULT NULL COMMENT '来源 IP',
    user_agent  varchar(255)             DEFAULT NULL COMMENT 'UA',
    fail_reason varchar(128)             DEFAULT NULL COMMENT '失败原因',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_user_time (user_id, create_time),
    KEY idx_admin_time (admin_id, create_time),
    KEY idx_tenant_time (tenant_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='登录日志（只追加）';

-- A8 登录会话：一次登录一条，用于会话跟踪、强制下线、设备管理
-- 与 login_log 的分工：login_log 记「尝试」，本表记「仍然有效的登录态」
CREATE TABLE user_session (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    principal_type varchar(16)     NOT NULL COMMENT 'PLATFORM_ADMIN/TENANT_MEMBER',
    principal_id   bigint unsigned NOT NULL COMMENT '主体 ID',
    tenant_id      bigint                   DEFAULT NULL COMMENT '租户成员登录时选择的团队',
    session_id     varchar(64)     NOT NULL COMMENT '会话标识，签发 refresh token 时写入',
    refresh_hash   varchar(128)             DEFAULT NULL COMMENT 'refresh token 的 SHA-256，不存明文',
    login_type     varchar(24)     NOT NULL DEFAULT 'PASSWORD' COMMENT 'PASSWORD/EMAIL_CODE/SMS_CODE/WECHAT/SSO',
    ip             varchar(64)              DEFAULT NULL COMMENT '登录 IP',
    user_agent     varchar(255)             DEFAULT NULL COMMENT 'UA',
    device         varchar(64)              DEFAULT NULL COMMENT '设备标识，用于「常用设备」识别',
    last_active_at datetime                 DEFAULT NULL COMMENT '最后活跃时间',
    expires_at     datetime        NOT NULL COMMENT '会话过期时间',
    revoked_at     datetime                 DEFAULT NULL COMMENT '主动下线时间',
    status         varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/REVOKED/EXPIRED',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_id (session_id),
    KEY idx_principal (principal_type, principal_id, status),
    KEY idx_expire (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='登录会话（会话跟踪）';

-- A9 验证码：注册、邮箱/手机号认证、找回密码共用
-- 只存哈希不存明文；同 target+scene 只认最新一条，旧的靠 expire_at 自然失效
CREATE TABLE verification_code (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    scene       varchar(32)     NOT NULL COMMENT 'REGISTER/LOGIN/RESET_PASSWORD/BIND_EMAIL/BIND_PHONE',
    channel     varchar(16)     NOT NULL COMMENT 'EMAIL/SMS',
    target      varchar(128)    NOT NULL COMMENT '邮箱或手机号',
    code_hash   varchar(128)    NOT NULL COMMENT '验证码哈希',
    expire_at   datetime        NOT NULL COMMENT '过期时间，默认 5 分钟',
    used_at     datetime                 DEFAULT NULL COMMENT '使用时间，非空即已消费',
    send_ip     varchar(64)              DEFAULT NULL COMMENT '发送方 IP，用于限频',
    fail_count  int             NOT NULL DEFAULT 0 COMMENT '校验失败次数，超限作废',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_target_scene (target, scene, create_time),
    KEY idx_expire (expire_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='验证码（邮箱/手机号）';

-- A10 租户注销与数据交付：申请 → 审批 → 打包 → 交付 → 到期删除
-- 合规要求：客户退租必须能拿走自己的数据，且删除要有窗口期和审批留痕
CREATE TABLE tenant_offboarding (
    id                 bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id          bigint          NOT NULL COMMENT '申请注销的租户',
    request_no         varchar(64)     NOT NULL COMMENT '注销申请单号',
    reason             varchar(512)    NOT NULL COMMENT '注销原因，必填',
    applicant_id       bigint unsigned NOT NULL COMMENT '申请人 tenant_member（须为 OWNER）',
    approver_id        bigint unsigned          DEFAULT NULL COMMENT '审批人 platform_admin',
    status             varchar(16)     NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED/APPROVED/PACKING/READY/COMPLETED/REJECTED',
    data_package_key   varchar(255)             DEFAULT NULL COMMENT '数据包对象存储 key',
    package_size       bigint          NOT NULL DEFAULT 0 COMMENT '数据包字节数',
    package_expire_at  datetime                 DEFAULT NULL COMMENT '下载链接过期时间',
    scheduled_delete_at datetime                DEFAULT NULL COMMENT '计划物理删除时间，默认 30 天后',
    reject_reason      varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    completed_at       datetime                 DEFAULT NULL COMMENT '完成注销时间',
    create_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_request_no (request_no),
    KEY idx_tenant_status (tenant_id, status),
    CONSTRAINT chk_offboard_sep CHECK (approver_id IS NULL OR approver_id <> applicant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户注销与数据交付';

-- ============================================================================
-- 模块 B · 权限与 RBAC
-- ----------------------------------------------------------------------------
-- 统一权限目录 permission 是唯一真相源，三域共用，用 scope 区分：
--   PLATFORM 平台域（platform:*）  TENANT 租户域（team:*）  PROJECT 项目域（project:*）
-- 每个域各自维护角色、菜单、角色-权限、角色-菜单、主体-角色。
-- 校验链：登录 → 主体 → 角色 → 权限码集合 → 数据范围 → 接口二次校验。
-- ============================================================================

-- B1 统一权限目录：权限码全局唯一，scoped
CREATE TABLE permission (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    perm_code   varchar(96)     NOT NULL COMMENT '权限码，如 platform:tenant:create / team:member:invite / project:task:verify',
    perm_name   varchar(64)     NOT NULL COMMENT '权限名称',
    scope       varchar(16)     NOT NULL COMMENT '归属域 PLATFORM/TENANT/PROJECT',
    perm_type   varchar(16)     NOT NULL COMMENT 'MENU 菜单/BUTTON 按钮/API 接口',
    perm_group  varchar(32)     NOT NULL COMMENT '分组 rbac/tenant/task/plan/billing/support/audit',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark      varchar(255)             DEFAULT NULL COMMENT '说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (perm_code),
    KEY idx_scope_group (scope, perm_group)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='统一权限目录（三域共用）';

-- B2 平台角色：超管唯一（数据库兜底见 B4），其余可多个账号
CREATE TABLE platform_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码 PLATFORM_SUPER_ADMIN / PLATFORM_SUPPORT',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    is_unique   tinyint         NOT NULL DEFAULT 0 COMMENT '1 全平台唯一（超管）',
    data_scope  varchar(32)     NOT NULL DEFAULT 'ALL' COMMENT '数据范围 ALL/TENANT_SERVICE',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark      varchar(255)             DEFAULT NULL COMMENT '职责说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色';

-- B3 平台菜单：只控制导航，接口仍按权限码校验
CREATE TABLE platform_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    menu_code   varchar(64)     NOT NULL COMMENT '菜单编码，如 platform:orders',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父菜单，0 为根',
    menu_name   varchar(64)     NOT NULL COMMENT '菜单名称',
    route_path  varchar(128)    NOT NULL COMMENT '前端路由',
    perm_code   varchar(96)              DEFAULT NULL COMMENT '绑定权限码',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序，越小越前',
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_menu_code (menu_code),
    KEY idx_parent_sort (parent_id, sort_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台菜单';

-- B4 平台账号 ⇄ 平台角色
-- role_code 冗余 + super_slot 生成列：数据库层保证超管只能绑定一个账号
CREATE TABLE platform_admin_role (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    admin_id   bigint unsigned NOT NULL COMMENT '平台账号',
    role_id    bigint unsigned NOT NULL COMMENT '平台角色',
    role_code  varchar(64)     NOT NULL COMMENT '角色编码，冗余用于唯一约束与免 join',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    super_slot tinyint GENERATED ALWAYS AS (IF(role_code = 'PLATFORM_SUPER_ADMIN', 1, NULL)) VIRTUAL COMMENT '超管唯一槽',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_role (admin_id, role_id),
    UNIQUE KEY uk_super_slot (super_slot),
    KEY idx_role (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台账号角色关联（超管唯一约束）';

-- B5 平台角色 ⇄ 权限
CREATE TABLE platform_role_permission (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id    bigint unsigned NOT NULL COMMENT '平台角色',
    perm_code  varchar(96)     NOT NULL COMMENT '权限码，须存在于 permission(scope=PLATFORM)',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色权限关联';

-- B6 平台角色 ⇄ 菜单
CREATE TABLE platform_role_menu (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id    bigint unsigned NOT NULL COMMENT '平台角色',
    menu_id    bigint unsigned NOT NULL COMMENT '平台菜单',
    visible    tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色菜单关联';

-- B7 租户角色：内置四个（OWNER/ADMIN/MEMBER/VIEWER）+ 可选自定义
CREATE TABLE tenant_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码 TENANT_OWNER/TENANT_ADMIN/TENANT_MEMBER/TENANT_VIEWER',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    role_type   varchar(16)     NOT NULL DEFAULT 'BUILTIN' COMMENT 'BUILTIN 内置 / CUSTOM 自定义',
    data_scope  varchar(16)     NOT NULL DEFAULT 'TENANT' COMMENT '数据范围 TENANT 全团队 / SELF 仅本人',
    is_system   tinyint         NOT NULL DEFAULT 1 COMMENT '1 系统内置不可删',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark      varchar(255)             DEFAULT NULL COMMENT '职责说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_role_code (tenant_id, role_code),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户角色（团队后台 RBAC）';

-- B8 团队菜单目录：租户后台导航，15 页与原型一一对应
CREATE TABLE tenant_menu (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id       bigint          NOT NULL COMMENT '租户',
    menu_code       varchar(64)     NOT NULL COMMENT '菜单编码，如 team:workbench',
    parent_id       bigint unsigned NOT NULL DEFAULT 0 COMMENT '父菜单，0 为根',
    menu_name       varchar(64)     NOT NULL COMMENT '菜单名称',
    route_path      varchar(128)    NOT NULL COMMENT '前端路由',
    perm_code       varchar(96)              DEFAULT NULL COMMENT '绑定权限码',
    sort_no         int             NOT NULL DEFAULT 100 COMMENT '排序',
    visible         tinyint         NOT NULL DEFAULT 1 COMMENT '租户当前可见性',
    default_visible tinyint         NOT NULL DEFAULT 1 COMMENT '模板默认可见性',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_menu (tenant_id, menu_code),
    KEY idx_tenant_sort (tenant_id, sort_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='团队菜单目录';

-- B9 团队成员 ⇄ 租户角色（一人可多角色）
CREATE TABLE tenant_member_role (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    member_id  bigint unsigned NOT NULL COMMENT '团队成员',
    role_id    bigint unsigned NOT NULL COMMENT '租户角色',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_role (member_id, role_id),
    KEY idx_tenant_role (tenant_id, role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='团队成员租户角色关联';

-- B10 租户角色 ⇄ 权限
CREATE TABLE tenant_role_permission (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    role_id    bigint unsigned NOT NULL COMMENT '租户角色',
    perm_code  varchar(96)     NOT NULL COMMENT '权限码，须存在于 permission(scope=TENANT)',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, perm_code),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户角色权限关联';

-- B11 租户角色 ⇄ 菜单
CREATE TABLE tenant_role_menu (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    role_id    bigint unsigned NOT NULL COMMENT '租户角色',
    menu_id    bigint unsigned NOT NULL COMMENT '团队菜单',
    visible    tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户角色菜单关联';

-- B12 角色治理模板：平台维护的项目/租户角色模板，版本化
CREATE TABLE role_template (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code      varchar(64)     NOT NULL COMMENT '模板角色编码 PROJECT_LEAD/PROJECT_MEMBER/PROJECT_VIEWER',
    role_name      varchar(64)     NOT NULL COMMENT '角色名称',
    version        int             NOT NULL DEFAULT 1 COMMENT '版本号',
    scope          varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT '适用域 PROJECT/TENANT',
    permissions_json json          NOT NULL COMMENT '权限码数组',
    menus_json     json                     DEFAULT NULL COMMENT '菜单码数组',
    data_scope     varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT '数据范围 PROJECT/SELF',
    publish_status varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/VALIDATING/PUBLISHED/DEPRECATED',
    description    varchar(255)             DEFAULT NULL COMMENT '职责说明',
    published_by   bigint unsigned          DEFAULT NULL COMMENT '发布人（平台账号）',
    published_at   datetime                 DEFAULT NULL COMMENT '发布时间',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_version (role_code, version),
    KEY idx_scope_status (scope, publish_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='角色治理模板（平台维护，版本化）';

-- B13 租户角色模板库：租户内跨项目复用，受套餐 custom_role_limit 限制
CREATE TABLE tenant_role_template (
    id                      bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id               bigint          NOT NULL COMMENT '租户',
    role_code               varchar(64)     NOT NULL COMMENT '角色编码',
    role_name               varchar(64)     NOT NULL COMMENT '角色名称',
    version                 int             NOT NULL DEFAULT 1 COMMENT '版本号',
    source_role_template_id bigint unsigned          DEFAULT NULL COMMENT '来源平台模板',
    permissions_json        json            NOT NULL COMMENT '权限码数组',
    menus_json              json                     DEFAULT NULL COMMENT '菜单码数组',
    data_scope              varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT '数据范围 PROJECT/SELF',
    status                  varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    create_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_role_version (tenant_id, role_code, version),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户角色模板库';

-- ============================================================================
-- 模块 C · 项目与执行
-- ----------------------------------------------------------------------------
-- 项目是权限的第二层容器：项目内角色独立于团队身份，同一人在不同项目可不同角色。
-- 项目由 OWNER/ADMIN 直建，或 MEMBER 申请后审批建；项目内再分阶段、任务、计划。
--
-- 【六个业务对象 → 各自占几张表】（一个对象不是一张表，而是一簇）
--   模板   2 张  project_template + project_template_role
--                权限定义不在本模块，而在 B 模块 role_template.permissions_json，
--                通过 project_template.default_role_template_code 关联
--   项目   9 张  project / project_apply / project_apply_member / project_member
--                / project_role / project_menu / project_role_permission
--                / project_role_menu / project_member_role
--   阶段   2 张  project_phase + phase_acceptance
--   任务   7 张  task / task_condition / task_collaborator / task_comment
--                / task_event / task_delay_apply / task_dependency
--                （任务附件复用 E 模块 attachment，biz_type='TASK'，不另建表）
--   周计划 2 张  week_plan + plan_item(plan_level='WEEK')
--   日计划 2 张  daily_plan + plan_item(plan_level='DAY')
--   去重合计 23 张（plan_item 被周/日两种计划共用，上面两行各计了一次）
--
-- 【与角色体系的连接点】业务表不存任何权限字段，只存主体 ID
--   project.owner_member_id      → tenant_member.id
--                                  → tenant_member_role → tenant_role（团队身份）
--   project_member.member_id     → tenant_member.id（同一人跨项目多角色，权限不叠加）
--   project_member_role.role_id  → project_role.id
--                                  → project_role_permission → permission(scope='PROJECT')
--   task.assignee_id / creator_id / verifier_id → tenant_member.id
--   plan_item.member_id          → tenant_member.id
--   谁能建项目   tenant_role 持有 team:project:create
--   谁能派任务   project_role 持有 project:task:assign
--   谁能验收     project_role 持有 project:task:verify，且 verifier ≠ assignee（库内 CHECK 兜底）
--   谁能管计划   project_role 持有 project:plan:manage
-- ============================================================================

-- C1 项目模板：平台维护，团队建项目时选用，版本化下发
CREATE TABLE project_template (
    id                      bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tmpl_code               varchar(32)     NOT NULL COMMENT '模板编码 SOFTWARE/ENGINEERING/LEGAL/ECONOMIC/THESIS/CUSTOM',
    tmpl_name               varchar(64)     NOT NULL COMMENT '模板名称',
    version                 int             NOT NULL DEFAULT 1 COMMENT '版本号',
    status                  tinyint         NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    content_json            json                     DEFAULT NULL COMMENT '阶段与任务蓝图',
    publish_status          varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/VALIDATING/PUBLISHED/DEPRECATED',
    plan_scope              json                     DEFAULT NULL COMMENT '可用套餐数组',
    content_hash            char(64)                 DEFAULT NULL COMMENT '发布内容 SHA-256',
    published_by            bigint unsigned          DEFAULT NULL COMMENT '发布人',
    published_at            datetime                 DEFAULT NULL COMMENT '发布时间',
    changelog               varchar(1000)            DEFAULT NULL COMMENT '变更说明',
    source_version          int             NOT NULL DEFAULT 0 COMMENT '克隆来源版本',
    default_role_template_code varchar(64)          DEFAULT NULL COMMENT '默认角色模板编码',
    create_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tmpl_code_version (tmpl_code, version),
    KEY idx_publish_status (publish_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目模板';

-- C2 模板预置角色清单：项目创建时据此复制成 project_role
-- 注意命名：本表是「项目模板里预置了哪几个角色」（清单）；
--           B12 role_template 才是「角色有哪些权限」（定义）。两者顺序不同，勿混。
CREATE TABLE project_template_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    template_id bigint unsigned NOT NULL COMMENT '项目模板',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码 PROJECT_LEAD/PROJECT_MEMBER/PROJECT_VIEWER',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    remark      varchar(255)             DEFAULT NULL COMMENT '职责说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tmpl_role (template_id, role_code),
    KEY idx_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目模板预置角色清单';

-- C3 项目：tenant_id 行级隔离，project_code 租户内唯一
CREATE TABLE project (
    id                    bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id             bigint          NOT NULL COMMENT '租户',
    project_code          varchar(32)     NOT NULL COMMENT '项目编号 PRJ-YYYY-XXX，租户内唯一',
    project_name          varchar(128)    NOT NULL COMMENT '项目名称',
    goal                  varchar(512)    NOT NULL COMMENT '项目目标，20–500 字',
    description           text                     DEFAULT NULL COMMENT '项目说明',
    template_id           bigint unsigned          DEFAULT NULL COMMENT '来源模板',
    template_version      int             NOT NULL DEFAULT 1 COMMENT '建项目时的模板版本',
    template_content_hash char(64)                 DEFAULT NULL COMMENT '建项目时的模板内容哈希',
    industry              varchar(32)              DEFAULT NULL COMMENT '行业',
    owner_member_id       bigint unsigned          DEFAULT NULL COMMENT '项目负责人（必须是项目成员）',
    start_date            date                     DEFAULT NULL COMMENT '计划开始',
    end_date              date                     DEFAULT NULL COMMENT '计划结束',
    role_policy_version   int             NOT NULL DEFAULT 1 COMMENT '角色策略版本',
    verifier_policy       varchar(24)     NOT NULL DEFAULT 'PHASE_OWNER' COMMENT '验收人来源 PHASE_OWNER 阶段负责人 / PROJECT_OWNER 项目负责人 / DESIGNATED 指定验收人',
    default_verifier_member_id bigint unsigned   DEFAULT NULL COMMENT 'DESIGNATED 时的默认验收人，须为项目成员且不是任务负责人本人',
    status                varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/ARCHIVED',
    customized            tinyint         NOT NULL DEFAULT 0 COMMENT '1 项目内已改过角色/权限/菜单',
    create_time           datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time           datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted            tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (tenant_id, project_code),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_owner (owner_member_id),
    KEY idx_default_verifier (default_verifier_member_id),
    -- 指定验收人时必须真的指定了人，否则任务会找不到验收人
    CONSTRAINT chk_project_verifier CHECK (
        verifier_policy <> 'DESIGNATED' OR default_verifier_member_id IS NOT NULL
    ),
    CONSTRAINT chk_verifier_policy CHECK (
        verifier_policy IN ('PHASE_OWNER', 'PROJECT_OWNER', 'DESIGNATED')
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目';

-- C4 项目申请：MEMBER 发起，OWNER/ADMIN 审批，通过后服务端建项目
CREATE TABLE project_apply (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    apply_no      varchar(64)     NOT NULL COMMENT '申请单号',
    project_name  varchar(128)    NOT NULL COMMENT '拟建项目名称',
    goal          varchar(512)    NOT NULL COMMENT '项目目标，必填',
    template_id   bigint unsigned          DEFAULT NULL COMMENT '选用模板',
    member_count  int             NOT NULL DEFAULT 0 COMMENT '预招募人数，明细见 project_apply_member',
    applicant_id  bigint unsigned NOT NULL COMMENT '申请人 tenant_member',
    approver_id   bigint unsigned          DEFAULT NULL COMMENT '审批人 tenant_member',
    status        varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    project_id    bigint unsigned          DEFAULT NULL COMMENT '审批通过后生成的项目',
    apply_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approve_time  datetime                 DEFAULT NULL COMMENT '审批时间',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    KEY idx_tenant_status (tenant_id, status),
    CONSTRAINT chk_project_apply_sep CHECK (approver_id IS NULL OR approver_id <> applicant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目申请单';

-- C5 项目申请预招募成员：替代原来的 member_ids 逗号串
-- 好处：可校验成员真实存在、成员离职能级联清理、可记录每人建议角色
CREATE TABLE project_apply_member (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id       bigint          NOT NULL COMMENT '租户',
    apply_id        bigint unsigned NOT NULL COMMENT '项目申请',
    member_id       bigint unsigned NOT NULL COMMENT '拟招募的团队成员',
    suggest_role_code varchar(64)            DEFAULT NULL COMMENT '建议角色编码，审批时可改',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_member (apply_id, member_id),
    KEY idx_member (member_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目申请预招募成员';

-- C6 项目成员：加入/退出状态独立于角色，可先入项目后授角色
CREATE TABLE project_member (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    member_id   bigint unsigned NOT NULL COMMENT '团队成员',
    join_status varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/LEFT',
    joined_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    left_at     datetime                 DEFAULT NULL COMMENT '退出时间',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_member (project_id, member_id),
    KEY idx_tenant_member (tenant_id, member_id),
    KEY idx_project_status (project_id, join_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目成员';

-- C7 项目角色：从模板复制，项目内可裁剪；编码在项目内唯一
CREATE TABLE project_role (
    id                      bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id               bigint          NOT NULL COMMENT '租户',
    project_id              bigint unsigned NOT NULL COMMENT '项目',
    role_code               varchar(64)     NOT NULL COMMENT '角色编码',
    role_name               varchar(64)     NOT NULL COMMENT '角色名称',
    role_type               varchar(16)     NOT NULL DEFAULT 'BUILTIN' COMMENT 'BUILTIN 内置 / CUSTOM 自定义',
    data_scope              varchar(32)     NOT NULL DEFAULT 'PROJECT' COMMENT '数据范围 PROJECT/SELF',
    source_role_template_id bigint unsigned          DEFAULT NULL COMMENT '来源角色模板',
    source_role_code        varchar(64)              DEFAULT NULL COMMENT '来源模板角色编码',
    template_version        int             NOT NULL DEFAULT 1 COMMENT '模板版本',
    is_customized           tinyint         NOT NULL DEFAULT 0 COMMENT '1 已裁剪',
    status                  tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark                  varchar(255)             DEFAULT NULL COMMENT '职责说明',
    create_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted              tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_role_code (tenant_id, project_id, role_code),
    KEY idx_project (project_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色';

-- C8 项目菜单：项目内导航，模板下发后可裁剪
CREATE TABLE project_menu (
    id                 bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id          bigint          NOT NULL COMMENT '租户',
    project_id         bigint unsigned NOT NULL COMMENT '项目',
    menu_code          varchar(64)     NOT NULL COMMENT '菜单编码',
    parent_id          bigint unsigned NOT NULL DEFAULT 0 COMMENT '父菜单',
    menu_name          varchar(64)     NOT NULL COMMENT '菜单名称',
    route_path         varchar(128)    NOT NULL COMMENT '前端路由',
    perm_code          varchar(96)              DEFAULT NULL COMMENT '绑定权限码',
    sort_no            int             NOT NULL DEFAULT 100 COMMENT '排序',
    visible            tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    source_template_id bigint unsigned          DEFAULT NULL COMMENT '来源模板',
    is_customized      tinyint         NOT NULL DEFAULT 0 COMMENT '1 已裁剪',
    create_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_menu_code (project_id, menu_code),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目菜单';

-- C9 项目角色 ⇄ 权限
CREATE TABLE project_role_permission (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    role_id     bigint unsigned NOT NULL COMMENT '项目角色',
    perm_code   varchar(96)     NOT NULL COMMENT '权限码，须存在于 permission(scope=PROJECT)',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, perm_code),
    KEY idx_project (project_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色权限关联';

-- C10 项目角色 ⇄ 菜单
CREATE TABLE project_role_menu (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    project_id bigint unsigned NOT NULL COMMENT '项目',
    role_id    bigint unsigned NOT NULL COMMENT '项目角色',
    menu_id    bigint unsigned NOT NULL COMMENT '项目菜单',
    visible    tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id),
    KEY idx_project (project_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色菜单关联';

-- C11 成员 ⇄ 项目角色：一人多项目多角色，权限不跨项目叠加
CREATE TABLE project_member_role (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  bigint          NOT NULL COMMENT '租户',
    project_id bigint unsigned NOT NULL COMMENT '项目',
    member_id  bigint unsigned NOT NULL COMMENT '团队成员',
    role_id    bigint unsigned NOT NULL COMMENT '项目角色',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_member_role (project_id, member_id, role_id),
    KEY idx_member (member_id),
    KEY idx_role (role_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='成员项目角色关联';

-- C12 项目阶段：由项目负责人拆分，阶段负责人可验收该阶段任务
CREATE TABLE project_phase (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '租户',
    project_id     bigint unsigned NOT NULL COMMENT '项目',
    phase_name     varchar(64)     NOT NULL COMMENT '阶段名称',
    sort_no        int             NOT NULL DEFAULT 100 COMMENT '排序',
    start_date     date                     DEFAULT NULL COMMENT '开始日期',
    end_date       date                     DEFAULT NULL COMMENT '结束日期',
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DOING/DONE',
    owner_member_id bigint unsigned         DEFAULT NULL COMMENT '阶段负责人',
    accept_status  varchar(16)     NOT NULL DEFAULT 'NONE' COMMENT 'NONE/SUBMITTED/DONE/REJECTED',
    retro_project_doc_id bigint unsigned     DEFAULT NULL COMMENT '阶段复盘页，验收通过后自动生成并回填',
    accepted_by    bigint unsigned          DEFAULT NULL COMMENT '验收人',
    accepted_at    datetime                 DEFAULT NULL COMMENT '验收时间',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_phase (project_id, phase_name),
    UNIQUE KEY uk_project_phase_id (project_id, id) COMMENT '供 task(project_id, phase_id) 复合校验/外键引用',
    KEY idx_project_sort (project_id, sort_no),
    KEY idx_phase_owner (owner_member_id),
    KEY idx_retro_page (retro_project_doc_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目阶段';

-- C13 阶段验收单：阶段负责人提交，项目负责人/管理员验收
-- 同一人对同一阶段可多轮提交（驳回后重提），用 round 区分，历史轮次不覆盖
CREATE TABLE phase_acceptance (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    phase_id     bigint unsigned NOT NULL COMMENT '阶段',
    round        int             NOT NULL DEFAULT 1 COMMENT '第几轮提交，驳回后重提递增',
    applicant_id bigint unsigned NOT NULL COMMENT '提交人',
    approver_id  bigint unsigned          DEFAULT NULL COMMENT '验收人',
    result       varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    reason       varchar(255)             DEFAULT NULL COMMENT '说明或驳回原因',
    applied_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    approved_at  datetime                 DEFAULT NULL COMMENT '验收时间',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_phase_applicant_round (phase_id, applicant_id, round),
    KEY idx_tenant_result (tenant_id, result),
    CONSTRAINT chk_phase_accept_sep CHECK (approver_id IS NULL OR approver_id <> applicant_id),
    CONSTRAINT chk_phase_round CHECK (round >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='阶段验收单';

-- C14 任务：唯一负责人 + 至少 1 条完成条件；提交与验收分离
-- 数据库兜底：验收人不能是任务负责人本人（负责人提交、他人验收）
-- 说明：创建人可以是验收人——项目负责人派任务并验收是正常流程
CREATE TABLE task (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '租户',
    project_id     bigint unsigned NOT NULL COMMENT '项目',
    task_no        varchar(32)     NOT NULL COMMENT '任务编号 TSK-YYYY-NNN，租户内唯一',
    phase_id       bigint unsigned          DEFAULT NULL COMMENT '阶段',
    task_title     varchar(200)    NOT NULL COMMENT '任务标题',
    task_desc      text                     COMMENT '任务描述',
    assignee_id    bigint unsigned NOT NULL COMMENT '唯一负责人',
    creator_id     bigint unsigned NOT NULL COMMENT '创建人',
    verifier_id    bigint unsigned          DEFAULT NULL COMMENT '验收人：项目负责人或阶段负责人',
    priority       varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/URGENT',
    status         varchar(24)     NOT NULL DEFAULT 'TODO' COMMENT 'TODO/DOING/BLOCKED/SUBMITTED/DONE/REJECTED/REOPENED',
    due_date       date                     DEFAULT NULL COMMENT '截止日期',
    submitted_at   datetime                 DEFAULT NULL COMMENT '提交时间',
    verified_at    datetime                 DEFAULT NULL COMMENT '验收时间',
    reject_reason  varchar(255)             DEFAULT NULL COMMENT '退回原因',
    estimate_hours decimal(6, 2)            DEFAULT NULL COMMENT '预估工时',
    actual_hours   decimal(6, 2)            DEFAULT NULL COMMENT '实际工时',
    blocked_reason varchar(255)             DEFAULT NULL COMMENT '阻塞原因',
    blocked_at     datetime                 DEFAULT NULL COMMENT '阻塞时间',
    completed_at   datetime                 DEFAULT NULL COMMENT '完成时间',
    labels         varchar(255)             DEFAULT NULL COMMENT '标签，逗号分隔',
    version        int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_no (tenant_id, task_no),
    -- 项目任务看板：项目 + 状态 + 截止日（覆盖排序，无需回表取 due_date）
    KEY idx_project_status_due (project_id, status, due_date),
    -- 项目内某人负责的任务（项目成员页）
    KEY idx_project_assignee (project_id, assignee_id, status),
    -- 「我的任务」跨项目：不带 project_id，走这条
    KEY idx_assignee_status (assignee_id, status, due_date),
    -- 「待我验收」：verifier 视角
    KEY idx_verifier_status (verifier_id, status, submitted_at),
    -- 阶段任务列表 + 逾期扫描
    KEY idx_phase_status (phase_id, status),
    KEY idx_tenant_due (tenant_id, status, due_date),
    CONSTRAINT chk_task_no_self_verify CHECK (
        verifier_id IS NULL OR verifier_id <> assignee_id
    ),
    CONSTRAINT chk_task_hours CHECK (
        (estimate_hours IS NULL OR estimate_hours >= 0) AND (actual_hours IS NULL OR actual_hours >= 0)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务';

-- C15 任务完成条件：至少 1 条必选，未勾选不能提交
CREATE TABLE task_condition (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    task_id     bigint unsigned NOT NULL COMMENT '任务',
    content     varchar(255)    NOT NULL COMMENT '条件内容',
    required    tinyint         NOT NULL DEFAULT 1 COMMENT '1 必选 0 可选',
    checked     tinyint         NOT NULL DEFAULT 0 COMMENT '1 已勾选',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_condition (task_id, content),
    KEY idx_task_sort (task_id, sort_no),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务完成条件';

-- C16 任务协作者：可参与、可评论，但验收职责仍以负责人为准
CREATE TABLE task_collaborator (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    task_id     bigint unsigned NOT NULL COMMENT '任务',
    member_id   bigint unsigned NOT NULL COMMENT '协作者',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_collaborator (task_id, member_id),
    KEY idx_member (member_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务协作者';

-- C17 任务评论
CREATE TABLE task_comment (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    task_id      bigint unsigned NOT NULL COMMENT '任务',
    member_id    bigint unsigned NOT NULL COMMENT '评论人',
    content      text            NOT NULL COMMENT '内容',
    content_type varchar(16)     NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/IMAGE/FILE',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_task_time (task_id, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务评论';

-- C18 任务事件流：状态/负责人/截止日变更时间线，考核与追溯依据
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
    KEY idx_task_time (task_id, create_time),
    KEY idx_tenant_type (tenant_id, event_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务事件流';

-- C19 任务延期申请：负责人申请，审批人不能是自己
-- 单次≤7 天、累计≤2 次由服务层校验，库内先兜住"新截止必须晚于原截止"
CREATE TABLE task_delay_apply (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    apply_no      varchar(64)     NOT NULL COMMENT '申请单号',
    task_id       bigint unsigned NOT NULL COMMENT '任务',
    applicant_id  bigint unsigned NOT NULL COMMENT '申请人，必须是任务负责人',
    original_due  date            NOT NULL COMMENT '原截止日期',
    new_due       date            NOT NULL COMMENT '申请截止日期',
    delay_days    int             NOT NULL COMMENT '延期天数，服务端重算',
    apply_times   int             NOT NULL DEFAULT 1 COMMENT '该任务第几次申请，累计≤2',
    reason        varchar(512)    NOT NULL COMMENT '延期原因，必填',
    remedy_plan   varchar(512)             DEFAULT NULL COMMENT '逾期补救计划，已逾期时必填',
    approver_id   bigint unsigned          DEFAULT NULL COMMENT '审批人',
    status        varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/CANCELLED',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    applied_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approved_time datetime                 DEFAULT NULL COMMENT '审批时间',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    UNIQUE KEY uk_task_times (task_id, apply_times) COMMENT '同一任务第 N 次唯一，并发下也超不过累计上限',
    KEY idx_tenant_status (tenant_id, status),
    CONSTRAINT chk_delay_separation CHECK (approver_id IS NULL OR approver_id <> applicant_id),
    CONSTRAINT chk_delay_forward CHECK (new_due > original_due),
    CONSTRAINT chk_delay_days CHECK (delay_days > 0 AND delay_days <= 7)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务延期申请';

-- C20 任务依赖：A 完成后才能开始 B，用于甘特图与关键路径
-- 只能防自依赖；多跳成环（A→B→C→A）由服务层 DFS 检测，库内无法表达
CREATE TABLE task_dependency (
    id                bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id         bigint          NOT NULL COMMENT '租户',
    project_id        bigint unsigned NOT NULL COMMENT '项目，冗余用于范围校验与整图拉取',
    task_id           bigint unsigned NOT NULL COMMENT '后置任务（依赖方）',
    depends_on_task_id bigint unsigned NOT NULL COMMENT '前置任务（被依赖方）',
    dependency_type   varchar(8)      NOT NULL DEFAULT 'FS' COMMENT 'FS 完成-开始 / SS 开始-开始 / FF 完成-完成',
    lag_days          int             NOT NULL DEFAULT 0 COMMENT '滞后天数，负数表示可提前',
    create_time       datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_dep (task_id, depends_on_task_id),
    KEY idx_dep (depends_on_task_id),
    KEY idx_project (project_id),
    KEY idx_tenant (tenant_id),
    CONSTRAINT chk_dep_not_self CHECK (task_id <> depends_on_task_id),
    CONSTRAINT chk_dep_type CHECK (dependency_type IN ('FS', 'SS', 'FF'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='任务依赖（甘特/关键路径）';

-- C21 周计划：项目维度，成员一周一条
CREATE TABLE week_plan (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '租户',
    project_id     bigint unsigned NOT NULL COMMENT '项目',
    phase_id       bigint unsigned          DEFAULT NULL COMMENT '阶段',
    member_id      bigint unsigned NOT NULL COMMENT '成员',
    week_start     date            NOT NULL COMMENT '周一日期',
    content        text                     COMMENT '计划内容',
    planned_hours  decimal(8, 2)   NOT NULL DEFAULT 0 COMMENT '本周计划工时',
    capacity_hours decimal(8, 2)   NOT NULL DEFAULT 40 COMMENT '成员周容量',
    status         varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/REVIEWED',
    version        int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_project_week (member_id, project_id, week_start),
    KEY idx_tenant_week (tenant_id, week_start),
    CONSTRAINT chk_week_hours CHECK (planned_hours >= 0 AND capacity_hours >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='周计划';

-- C22 日计划：成员一天一条，可回写日报
CREATE TABLE daily_plan (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    week_plan_id  bigint unsigned          DEFAULT NULL COMMENT '关联周计划',
    member_id     bigint unsigned NOT NULL COMMENT '成员',
    plan_date     date            NOT NULL COMMENT '日期',
    content       text                     COMMENT '计划内容',
    report        text                     COMMENT '日报回写',
    planned_hours decimal(6, 2)   NOT NULL DEFAULT 0 COMMENT '计划工时',
    actual_hours  decimal(6, 2)   NOT NULL DEFAULT 0 COMMENT '实际工时',
    status        varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/LOCKED',
    version       int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_date (member_id, plan_date),
    KEY idx_tenant_date (tenant_id, plan_date),
    CONSTRAINT chk_daily_hours CHECK (planned_hours >= 0 AND actual_hours >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='日计划';

-- C23 计划条目：把任务挂进周计划或日计划，补齐"任务 ↔ 计划"这条边
-- 设计取舍：不用 week_plan_id + daily_plan_id 两个可空外键，因为 MySQL 唯一索引
--           不约束 NULL，同一任务能重复排进同一计划；改用 plan_level + plan_id，
--           唯一键 (plan_level, plan_id, task_id) 才能真正去重。
CREATE TABLE plan_item (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    project_id    bigint unsigned NOT NULL COMMENT '项目，冗余用于按项目汇总工时',
    plan_level    varchar(8)      NOT NULL DEFAULT 'WEEK' COMMENT 'WEEK 周计划 / DAY 日计划',
    plan_id       bigint unsigned NOT NULL COMMENT '按 plan_level 解释：week_plan.id 或 daily_plan.id',
    task_id       bigint unsigned NOT NULL COMMENT '排入的任务',
    member_id     bigint unsigned NOT NULL COMMENT '承接人，须等于计划成员，服务层校验',
    planned_hours decimal(6, 2)   NOT NULL DEFAULT 0 COMMENT '本条目计划工时',
    actual_hours  decimal(6, 2)   NOT NULL DEFAULT 0 COMMENT '本条目实际工时',
    sort_no       int             NOT NULL DEFAULT 100 COMMENT '同日/同周内排序',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_plan_task (plan_level, plan_id, task_id) COMMENT '同一任务不可重复排进同一计划',
    KEY idx_task (task_id),
    KEY idx_member (member_id),
    KEY idx_project (project_id),
    KEY idx_tenant (tenant_id),
    CONSTRAINT chk_plan_level CHECK (plan_level IN ('WEEK', 'DAY')),
    CONSTRAINT chk_plan_item_hours CHECK (planned_hours >= 0 AND actual_hours >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='计划条目：任务与周/日计划的关联';

-- ============================================================================
-- 模块 D · 商业化
-- ----------------------------------------------------------------------------
-- 钱的两条链路：
--   收：下单 → 支付 → 渠道回调(幂等) → 授予权益快照(append-only) → 开票 → 确认收入
--   退：申请 → 客服受理初审(核事实) → 超管终审(定金额) → 渠道原路退回 → 回收权益 → 对账
-- 原则：金额服务端重算；权益以 tenant_subscription 快照为准，不信订单状态；
--       同单同时只允许一笔进行中的退款（active_slot 唯一）；三方分离由 CHECK 兜底。
-- ============================================================================

-- D1 套餐：价格、席位单价、权益配额
-- 同一套餐可多版本共存（改价不覆盖历史），订单与订阅都存 plan_version 快照
CREATE TABLE package_plan (
    id                bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    plan_code         varchar(32)     NOT NULL COMMENT '套餐编码 STARTER/TEAM/BUSINESS/ENTERPRISE',
    plan_name         varchar(64)     NOT NULL COMMENT '套餐名称',
    monthly_price     decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '月价（含基础席位）',
    year_discount     decimal(4, 2)   NOT NULL DEFAULT 0.80 COMMENT '年付折扣系数',
    seat_limit        int             NOT NULL DEFAULT 3 COMMENT '含基础席位数',
    seat_price        decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '超出席位单价/席/月',
    project_limit     int             NOT NULL DEFAULT 5 COMMENT '项目上限，-1 不限',
    audit_days        int             NOT NULL DEFAULT 90 COMMENT '审计保留天数',
    custom_role_limit int             NOT NULL DEFAULT 2 COMMENT '自定义项目角色上限，-1 不限',
    storage_gb        int             NOT NULL DEFAULT 1 COMMENT '存储配额 GB',
    api_limit         int             NOT NULL DEFAULT 0 COMMENT 'API 日调用上限，0 不限',
    trial_days        int             NOT NULL DEFAULT 0 COMMENT '试用天数',
    feature_json      json                     DEFAULT NULL COMMENT '功能开关与配额快照',
    plan_version      int             NOT NULL DEFAULT 1 COMMENT '套餐版本',
    effective_from    date                     DEFAULT NULL COMMENT '生效开始',
    effective_to      date                     DEFAULT NULL COMMENT '生效结束',
    status            tinyint         NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    create_time       datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_plan_code_version (plan_code, plan_version) COMMENT '改价时新增版本，不覆盖历史',
    KEY idx_plan_status (status, plan_code, plan_version)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='套餐';

-- D2 租户订阅权益快照：append-only，每次支付/退款生成新 seq
CREATE TABLE tenant_subscription (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id       bigint          NOT NULL COMMENT '租户',
    seq             int             NOT NULL COMMENT '快照序号，从 1 递增',
    prev_id         bigint unsigned          DEFAULT NULL COMMENT '上一条快照',
    plan_code       varchar(32)     NOT NULL COMMENT '套餐编码',
    plan_version    int             NOT NULL DEFAULT 1 COMMENT '套餐版本',
    seat_limit      int             NOT NULL COMMENT '席位上限',
    project_limit   int             NOT NULL COMMENT '项目上限',
    feature_json    json                     DEFAULT NULL COMMENT '权益快照，含 storage/api',
    period_start    date            NOT NULL COMMENT '服务期开始',
    period_end      date            NOT NULL COMMENT '服务期结束',
    status          varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/SUPERSEDED/REVOKED',
    source_order_no varchar(64)              DEFAULT NULL COMMENT '来源订单',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_seq (tenant_id, seq),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_period (period_end)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户订阅权益快照（append-only）';

-- D3 租户月度用量快照：续费与容量预警依据
CREATE TABLE tenant_usage_snapshot (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    stat_month    char(7)         NOT NULL COMMENT '统计月 YYYY-MM',
    seat_used     int             NOT NULL DEFAULT 0 COMMENT '已用席位',
    project_count int             NOT NULL DEFAULT 0 COMMENT '项目数',
    storage_mb    bigint          NOT NULL DEFAULT 0 COMMENT '存储用量 MB',
    api_calls     bigint          NOT NULL DEFAULT 0 COMMENT 'API 调用次数',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_month (tenant_id, stat_month)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户月度用量快照';

-- D4 订阅订单：金额口径固定为 小计-折扣-券抵扣=应付
CREATE TABLE subscription_order (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no        varchar(64)     NOT NULL COMMENT '订单号',
    tenant_id       bigint          NOT NULL COMMENT '租户',
    order_type      varchar(32)     NOT NULL COMMENT 'NEW 新购/RENEW 续费/SEAT_EXPAND 扩席',
    plan_code       varchar(32)     NOT NULL COMMENT '套餐编码',
    plan_version    int             NOT NULL DEFAULT 1 COMMENT '下单时套餐版本',
    billing_months  int             NOT NULL DEFAULT 1 COMMENT '账期月数',
    seat_count      int             NOT NULL DEFAULT 0 COMMENT '购买席位数',
    seat_unit_price decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '席位单价快照',
    extra_seat_count int            NOT NULL DEFAULT 0 COMMENT '超出席位数',
    subtotal        decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '小计=原价×月数+超席',
    discount        decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '年付/套餐折扣，退款需扣回',
    coupon_id       bigint unsigned          DEFAULT NULL COMMENT '使用的优惠券',
    coupon_amount   decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '券抵扣，退款不退',
    tax_amount      decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '税额',
    amount          decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '订单标金额（含税）',
    payable_amount  decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '应付=小计-折扣-券，服务端重算',
    currency        char(3)         NOT NULL DEFAULT 'CNY' COMMENT '币种',
    channel         varchar(32)              DEFAULT NULL COMMENT 'WECHAT/ALIPAY/BANK/FREE',
    trade_no        varchar(96)              DEFAULT NULL COMMENT '渠道流水号',
    status          varchar(24)     NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/PENDING/PAID/EFFECTIVE/REFUNDING/REFUNDED/CLOSED',
    grant_status    varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT '权益授予 PENDING/GRANTED/RETRY/FAILED',
    grant_retry     int             NOT NULL DEFAULT 0 COMMENT '授予重试次数',
    idempotency_key varchar(96)              DEFAULT NULL COMMENT '下单幂等键',
    auto_renew      tinyint         NOT NULL DEFAULT 0 COMMENT '1 自动续费',
    paid_time       datetime                 DEFAULT NULL COMMENT '支付时间',
    period_start    date                     DEFAULT NULL COMMENT '服务期开始',
    period_end      date                     DEFAULT NULL COMMENT '服务期结束',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted      tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    UNIQUE KEY uk_idem (idempotency_key),
    KEY idx_tenant_type_status (tenant_id, order_type, status),
    KEY idx_status (status),
    CONSTRAINT chk_order_amount CHECK (subtotal >= 0 AND discount >= 0 AND coupon_amount >= 0 AND payable_amount >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订阅订单';

-- D5 订单事件时间线：只追加，用于对账与排障
CREATE TABLE order_event (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint                   DEFAULT NULL COMMENT '租户',
    order_no      varchar(64)     NOT NULL COMMENT '订单号',
    event_type    varchar(40)     NOT NULL COMMENT 'CREATE/PAY_INIT/PAY_SUCCESS/GRANT/EFFECTIVE/REFUND/CLOSE',
    from_status   varchar(24)              DEFAULT NULL COMMENT '变更前状态',
    to_status     varchar(24)              DEFAULT NULL COMMENT '变更后状态',
    operator_type varchar(16)     NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/PLATFORM_ADMIN/TENANT_MEMBER/CHANNEL',
    operator_id   bigint unsigned          DEFAULT NULL COMMENT '操作人',
    payload       json                     DEFAULT NULL COMMENT '事件负载',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_order_time (order_no, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单事件时间线';

-- D6 支付回调流水：(channel, trade_no) 唯一即幂等键
CREATE TABLE payment_notify (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no     varchar(64)     NOT NULL COMMENT '订单号',
    channel      varchar(32)     NOT NULL COMMENT '支付渠道',
    trade_no     varchar(96)     NOT NULL COMMENT '渠道流水号，幂等键',
    amount       decimal(12, 2)           DEFAULT NULL COMMENT '回调金额',
    currency     char(3)         NOT NULL DEFAULT 'CNY' COMMENT '币种',
    raw_body     text                     COMMENT '原始报文，脱敏后存',
    verify_pass  tinyint         NOT NULL DEFAULT 0 COMMENT '1 验签通过',
    processed    tinyint         NOT NULL DEFAULT 0 COMMENT '1 已处理',
    fail_reason  varchar(255)             DEFAULT NULL COMMENT '处理失败原因',
    processed_at datetime                 DEFAULT NULL COMMENT '处理时间',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '接收时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade (channel, trade_no),
    KEY idx_processed (processed, create_time),
    KEY idx_order_time (order_no, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='支付回调流水';

-- D7 退款单：申请≠初审≠终审；同单只能有一笔进行中
-- 说明：applicant 是租户成员，reviewer/approver 是平台账号，分属两套账号体系，
--       申请人与审批人天然不同人；数据库能兜底的是同一表内的"初审≠终审"。
CREATE TABLE refund_order (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no       varchar(64)     NOT NULL COMMENT '退款单号',
    order_no        varchar(64)     NOT NULL COMMENT '原订单号',
    tenant_id       bigint          NOT NULL COMMENT '租户',
    subscription_id bigint unsigned          DEFAULT NULL COMMENT '退款前权益快照',
    invoice_id      bigint unsigned          DEFAULT NULL COMMENT '需红冲的发票',
    amount          decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '申请退款金额',
    refund_amount   decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '折算应退金额，服务端重算',
    used_amount     decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '已使用周期扣减',
    discount_back   decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '年付折扣扣回',
    coupon_amount   decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '券抵扣，不退',
    fee             decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '渠道手续费',
    reason          varchar(255)    NOT NULL COMMENT '退款原因',
    reason_code     varchar(32)              DEFAULT NULL COMMENT 'DUPLICATE/CANCEL/SERVICE/OTHER',
    note            varchar(512)             DEFAULT NULL COMMENT '说明',
    evidence        varchar(512)             DEFAULT NULL COMMENT '凭证 URL 或说明',
    way             varchar(32)     NOT NULL COMMENT 'ORIGINAL 原路退回 / BANK 对公',
    status          varchar(24)     NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED/REVIEWING/APPROVED/REFUNDING/REFUNDED/REJECTED/FAILED',
    applicant_type  varchar(16)     NOT NULL DEFAULT 'TENANT_MEMBER' COMMENT '申请人主体 TENANT_MEMBER 组长申请 / PLATFORM_ADMIN 客服代申请',
    applicant_id    bigint unsigned          DEFAULT NULL COMMENT '申请人 ID，主体由 applicant_type 决定',
    reviewer_id     bigint unsigned          DEFAULT NULL COMMENT '初审人（平台客服）',
    approver_id     bigint unsigned          DEFAULT NULL COMMENT '终审人（超管）',
    refund_trade_no varchar(96)              DEFAULT NULL COMMENT '渠道退款流水号',
    retry_count     int             NOT NULL DEFAULT 0 COMMENT '退款重试次数',
    version         int             NOT NULL DEFAULT 0 COMMENT '乐观锁',
    applied_time    datetime                 DEFAULT NULL COMMENT '申请时间',
    reviewed_time   datetime                 DEFAULT NULL COMMENT '初审时间',
    approved_time   datetime                 DEFAULT NULL COMMENT '终审时间',
    refunded_time   datetime                 DEFAULT NULL COMMENT '退款成功时间',
    reject_reason   varchar(255)             DEFAULT NULL COMMENT '驳回/失败原因',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    active_slot     tinyint GENERATED ALWAYS AS (
        CASE WHEN status IN ('APPLIED', 'REVIEWING', 'APPROVED', 'REFUNDING') THEN 1 ELSE NULL END
    ) VIRTUAL COMMENT '进行中的唯一槽，保证同单只有一笔在途',
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    UNIQUE KEY uk_order_active (order_no, active_slot),
    KEY idx_status (status),
    KEY idx_tenant (tenant_id),
    CONSTRAINT chk_refund_amount CHECK (amount >= 0 AND refund_amount >= 0 AND used_amount >= 0 AND discount_back >= 0),
    CONSTRAINT chk_refund_applicant_type CHECK (applicant_type IN ('TENANT_MEMBER', 'PLATFORM_ADMIN')),
    CONSTRAINT chk_refund_three_sep CHECK (
        reviewer_id IS NULL OR approver_id IS NULL OR reviewer_id <> approver_id
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款单';

-- D8 退款事件时间线
CREATE TABLE refund_event (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint                   DEFAULT NULL COMMENT '租户',
    refund_no     varchar(64)     NOT NULL COMMENT '退款单号',
    event_type    varchar(40)     NOT NULL COMMENT 'APPLY/REVIEW/APPROVE/REJECT/REFUND/FAIL/RETRY',
    from_status   varchar(24)              DEFAULT NULL COMMENT '变更前状态',
    to_status     varchar(24)              DEFAULT NULL COMMENT '变更后状态',
    operator_type varchar(16)     NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/PLATFORM_ADMIN/TENANT_MEMBER/CHANNEL',
    operator_id   bigint unsigned          DEFAULT NULL COMMENT '操作人',
    payload       json                     DEFAULT NULL COMMENT '事件负载',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_refund_time (refund_no, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款事件时间线';

-- D9 退款回调流水
CREATE TABLE refund_notify (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no       varchar(64)     NOT NULL COMMENT '退款单号',
    channel         varchar(32)     NOT NULL COMMENT '支付渠道',
    refund_trade_no varchar(96)     NOT NULL COMMENT '渠道退款流水号，幂等键',
    amount          decimal(12, 2)           DEFAULT NULL COMMENT '退款金额',
    raw_body        text                     COMMENT '原始报文',
    verify_pass     tinyint         NOT NULL DEFAULT 0 COMMENT '1 验签通过',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '接收时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_refund_trade (channel, refund_trade_no),
    KEY idx_refund (refund_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款回调流水';

-- D10 发票：一张订单可开一张有效票，红冲另起一票
CREATE TABLE invoice (
    id               bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id        bigint          NOT NULL COMMENT '租户',
    order_no         varchar(64)     NOT NULL COMMENT '订单号',
    invoice_no       varchar(64)              DEFAULT NULL COMMENT '发票号，唯一',
    invoice_type     varchar(16)     NOT NULL COMMENT 'NORMAL 普票 / SPECIAL 专票',
    title            varchar(128)    NOT NULL COMMENT '发票抬头',
    tax_no           varchar(64)              DEFAULT NULL COMMENT '纳税人识别号',
    amount           decimal(12, 2)  NOT NULL COMMENT '价税合计',
    tax_rate         decimal(5, 2)   NOT NULL DEFAULT 0.00 COMMENT '税率 %',
    tax_amount       decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '税额',
    status           varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ISSUED/RED/VOID/REJECTED',
    red_of_invoice_id bigint unsigned         DEFAULT NULL COMMENT '红冲的原发票',
    pdf_key          varchar(255)             DEFAULT NULL COMMENT '对象存储 PDF key',
    applicant_id     bigint unsigned          DEFAULT NULL COMMENT '申请人',
    issued_time      datetime                 DEFAULT NULL COMMENT '开具时间',
    create_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    active_slot      tinyint GENERATED ALWAYS AS (
        CASE WHEN status IN ('PENDING', 'ISSUED') THEN 1 ELSE NULL END
    ) VIRTUAL COMMENT '有效票唯一槽，保证一张订单同时只有一张有效发票',
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_no (invoice_no),
    UNIQUE KEY uk_order_active (order_no, active_slot),
    KEY idx_tenant (tenant_id),
    KEY idx_red_of (red_of_invoice_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='发票';

-- D11 优惠券定义
CREATE TABLE coupon (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    code           varchar(32)     NOT NULL COMMENT '券码',
    coupon_type    varchar(16)     NOT NULL COMMENT 'AMOUNT 满减 / PERCENT 折扣',
    discount_value decimal(10, 2)  NOT NULL COMMENT '面额或折扣系数',
    min_amount     decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '最低订单金额',
    max_discount   decimal(12, 2)           DEFAULT NULL COMMENT '折扣封顶',
    applies_to     json                     DEFAULT NULL COMMENT '适用套餐数组',
    quota          int             NOT NULL DEFAULT 0 COMMENT '发行量，0 不限',
    used           int             NOT NULL DEFAULT 0 COMMENT '已使用量',
    start_time     datetime        NOT NULL COMMENT '生效时间',
    end_time       datetime        NOT NULL COMMENT '失效时间',
    status         varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED/EXPIRED',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_code (code),
    KEY idx_status_time (status, start_time, end_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='优惠券定义';

-- D12 券核销：锁定 → 使用 / 释放，绑定订单
CREATE TABLE coupon_redemption (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    coupon_id   bigint unsigned NOT NULL COMMENT '优惠券',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    order_no    varchar(64)     NOT NULL COMMENT '订单号',
    status      varchar(16)     NOT NULL DEFAULT 'LOCKED' COMMENT 'LOCKED/USED/RELEASED',
    locked_at   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '锁定时间',
    used_at     datetime                 DEFAULT NULL COMMENT '使用时间',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_order (coupon_id, order_no),
    KEY idx_tenant_status (tenant_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='优惠券核销';

-- D13 渠道账单：与渠道对账的原始凭据
CREATE TABLE channel_bill (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    channel     varchar(32)     NOT NULL COMMENT '支付渠道',
    trade_no    varchar(96)     NOT NULL COMMENT '渠道流水号',
    bill_type   varchar(16)     NOT NULL COMMENT 'PAY 收款 / REFUND 退款',
    amount      decimal(12, 2)  NOT NULL COMMENT '金额',
    fee         decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '渠道手续费',
    bill_time   datetime        NOT NULL COMMENT '账单时间',
    raw_body    text                     COMMENT '原始行',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '导入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade_type (channel, trade_no, bill_type),
    KEY idx_bill_time (bill_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='渠道账单';

-- D14 对账差异池：对不上的先入池再处理
CREATE TABLE recon_diff (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    diff_no     varchar(64)     NOT NULL COMMENT '差异单号',
    channel     varchar(32)              DEFAULT NULL COMMENT '渠道',
    trade_no    varchar(96)              DEFAULT NULL COMMENT '渠道流水号',
    order_no    varchar(64)              DEFAULT NULL COMMENT '订单号',
    diff_type   varchar(24)     NOT NULL COMMENT 'AMOUNT_MISMATCH/MISSING_ORDER/MISSING_BILL/FEE_DIFF',
    amount      decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '差异金额',
    status      varchar(16)     NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/RESOLVED/IGNORED',
    resolved_by bigint unsigned          DEFAULT NULL COMMENT '处理人',
    resolved_at datetime                 DEFAULT NULL COMMENT '处理时间',
    remark      varchar(512)             DEFAULT NULL COMMENT '处理说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_diff_no (diff_no),
    KEY idx_status (status),
    KEY idx_order (order_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='对账差异池';

-- D15 平台成本：算毛利/净利用，仅超管可见
CREATE TABLE platform_cost_record (
    id              bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    cost_no         varchar(64)     NOT NULL COMMENT '成本单号',
    cost_type       varchar(32)     NOT NULL COMMENT 'PAYMENT_FEE/CLOUD/STORAGE/SMS/THIRD_PARTY/PAYROLL/MARKETING/ADMIN',
    cost_name       varchar(128)    NOT NULL COMMENT '成本项名称',
    amount          decimal(12, 2)  NOT NULL COMMENT '金额',
    period          char(7)         NOT NULL COMMENT '所属月 YYYY-MM',
    allocation_rule varchar(64)              DEFAULT NULL COMMENT '分摊方式：按席位/按项目/固定',
    tenant_id       bigint                   DEFAULT NULL COMMENT '可归集到租户',
    created_by      bigint unsigned          DEFAULT NULL COMMENT '录入人',
    create_time     datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cost_no (cost_no),
    KEY idx_period_type (period, cost_type),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台成本记录';

-- D16 催收任务：到期前提醒与逾期停服，按「订单 + 阶段」唯一，避免重复催
-- 阶段：T7 到期前 7 天 / T3 / T1 / O1 逾期 1 天 / O7 逾期 7 天 / SUSPEND 停服
CREATE TABLE dunning_task (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '租户',
    order_no       varchar(64)     NOT NULL COMMENT '关联订单',
    stage          varchar(16)     NOT NULL COMMENT 'T7/T3/T1/O1/O7/SUSPEND',
    channel        varchar(16)     NOT NULL DEFAULT 'BOTH' COMMENT 'EMAIL/SMS/IN_APP/BOTH',
    remind_count   int             NOT NULL DEFAULT 0 COMMENT '已提醒次数',
    next_run_at    datetime                 DEFAULT NULL COMMENT '下次执行时间',
    last_remind_at datetime                 DEFAULT NULL COMMENT '最近提醒时间',
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SENT/SKIPPED/DONE',
    note           varchar(255)             DEFAULT NULL COMMENT '跳过或备注原因',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_stage (order_no, stage),
    KEY idx_due (status, next_run_at),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='催收任务（续费提醒与停服）';

-- ============================================================================
-- 模块 E · 客服与协作
-- ----------------------------------------------------------------------------
-- 平台客服是租户的唯一服务窗口：注册/登录协助、开通、订单、退款受理初审、
-- 工单、回访。客服默认看不到租户业务正文；排障需租户主动授权，≤24h 自动失效，
-- 且授权全程写 operation_log。客服不能终审退款、不能分配权限/菜单/角色。
-- ============================================================================

-- E1 客服工单
CREATE TABLE support_ticket (
    id                bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id         bigint          NOT NULL COMMENT '所属租户',
    ticket_no         varchar(64)     NOT NULL COMMENT '工单号',
    category          varchar(32)     NOT NULL COMMENT 'ACCOUNT 账号/BILLING 账单/INVITE 激活/PERMISSION 权限/BUSINESS 业务',
    title             varchar(128)    NOT NULL COMMENT '标题',
    content           text            NOT NULL COMMENT '问题描述',
    priority          varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH/URGENT',
    status            varchar(20)     NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PROCESSING/WAITING/RESOLVED/CLOSED',
    submitter_id      bigint unsigned NOT NULL COMMENT '提交人',
    submitter_type    varchar(16)     NOT NULL COMMENT 'TENANT_MEMBER/PLATFORM_ADMIN',
    assignee_id       bigint unsigned          DEFAULT NULL COMMENT '处理客服 platform_admin',
    need_grant        tinyint         NOT NULL DEFAULT 0 COMMENT '1 需要业务只读授权',
    first_response_at datetime                 DEFAULT NULL COMMENT '首次响应时间，SLA 起点',
    resolve_due_at    datetime                 DEFAULT NULL COMMENT '解决期限',
    sla_status        varchar(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/AT_RISK/OVERDUE',
    csat              tinyint                  DEFAULT NULL COMMENT '满意度 1–5',
    related_order_no  varchar(64)              DEFAULT NULL COMMENT '关联订单号',
    escalated_to      bigint unsigned          DEFAULT NULL COMMENT '升级给谁（超管）',
    closed_by         bigint unsigned          DEFAULT NULL COMMENT '关闭人',
    resolve_time      datetime                 DEFAULT NULL COMMENT '解决时间',
    close_time        datetime                 DEFAULT NULL COMMENT '关闭时间',
    create_time       datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted        tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_assignee (assignee_id),
    KEY idx_sla (sla_status, resolve_due_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='客服工单';

-- E2 工单回复：内部备注对租户不可见
CREATE TABLE support_ticket_reply (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    ticket_id   bigint unsigned NOT NULL COMMENT '工单',
    sender_id   bigint unsigned NOT NULL COMMENT '回复人',
    sender_type varchar(16)     NOT NULL COMMENT 'TENANT_MEMBER/PLATFORM_ADMIN/SYSTEM',
    content     text            NOT NULL COMMENT '回复内容',
    is_internal tinyint         NOT NULL DEFAULT 0 COMMENT '1 仅客服可见的内部备注',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_ticket_time (ticket_id, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='工单回复';

-- E3 客服业务只读授权：租户组长/管理员授予，≤24h 自动失效
CREATE TABLE support_grant (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '被授权租户',
    ticket_id      bigint unsigned          DEFAULT NULL COMMENT '关联工单',
    grantee_id     bigint unsigned NOT NULL COMMENT '被授权客服 platform_admin',
    granter_id     bigint unsigned NOT NULL COMMENT '授权人 tenant_member（OWNER/ADMIN）',
    scope          varchar(64)     NOT NULL COMMENT '授权范围，如 task:read,project:read；不含写权限',
    reason         varchar(255)    NOT NULL COMMENT '授权原因',
    request_status varchar(16)     NOT NULL DEFAULT 'REQUESTED' COMMENT 'REQUESTED/APPROVED/REJECTED/ACTIVE/EXPIRED/REVOKED',
    requested_by   bigint unsigned          DEFAULT NULL COMMENT '申请人（客服）',
    approved_by    bigint unsigned          DEFAULT NULL COMMENT '批准人（租户）',
    approved_at    datetime                 DEFAULT NULL COMMENT '批准时间',
    reject_reason  varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    effective_from datetime        NOT NULL COMMENT '生效时间',
    effective_to   datetime        NOT NULL COMMENT '失效时间，与生效间隔≤24h',
    status         varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/EXPIRED/REVOKED',
    revoke_time    datetime                 DEFAULT NULL COMMENT '提前撤销时间',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_grantee (grantee_id),
    KEY idx_request_status (request_status, effective_to),
    CONSTRAINT chk_grant_window CHECK (effective_to > effective_from),
    CONSTRAINT chk_grant_24h CHECK (effective_to <= DATE_ADD(effective_from, INTERVAL 24 HOUR))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='客服业务只读授权';

-- E4 附件元数据：文件本体在对象存储，本表只存 key 与归属
CREATE TABLE attachment (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    biz_type    varchar(32)     NOT NULL COMMENT 'TASK/TASK_COMMENT/SUPPORT_TICKET/PROJECT/INVOICE',
    biz_id      bigint unsigned NOT NULL COMMENT '业务对象 ID',
    file_name   varchar(200)    NOT NULL COMMENT '原始文件名',
    object_key  varchar(255)    NOT NULL COMMENT '对象存储 key，如 tenant/1/task/9/uuid.png',
    file_size   bigint          NOT NULL DEFAULT 0 COMMENT '字节数',
    mime_type   varchar(96)              DEFAULT NULL COMMENT 'MIME 类型',
    uploader_id bigint unsigned NOT NULL COMMENT '上传人',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_object_key (object_key),
    KEY idx_biz (tenant_id, biz_type, biz_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='附件元数据';

-- G9 文档评论：类飞书的行内评论，锚定到某个块，可回复、可解决
-- 与 task_comment 的区别：这里评论的是文档内容（block_id），不推进任何状态机
CREATE TABLE project_doc_comment (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    doc_id      bigint unsigned NOT NULL COMMENT '文档',
    block_id    varchar(64)              DEFAULT NULL COMMENT '锚定的块 ID，为空表示整篇评论',
    author_id   bigint unsigned NOT NULL COMMENT '评论人 tenant_member',
    content     varchar(1000)   NOT NULL COMMENT '评论内容',
    reply_to_id bigint unsigned          DEFAULT NULL COMMENT '回复的评论',
    resolved    tinyint         NOT NULL DEFAULT 0 COMMENT '1 已解决，行内标记折叠',
    resolved_by bigint unsigned          DEFAULT NULL COMMENT '解决人',
    resolved_at datetime                 DEFAULT NULL COMMENT '解决时间',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_doc_time (doc_id, create_time),
    KEY idx_doc_block (doc_id, block_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='文档行内评论';

-- ============================================================================
-- 模块 F · 治理与基础设施
-- ----------------------------------------------------------------------------
-- operation_log 一本账承担 审计/登录/安全/操作 四类留痕，只追加不更新不删除。
-- outbox_event 保证"本地事务 + 消息投递"最终一致；notification 存站内信。
-- ============================================================================

-- F1 操作/审计一本账（只追加）
CREATE TABLE operation_log (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    log_type    varchar(16)     NOT NULL COMMENT 'OPERATION/AUDIT/LOGIN/SECURITY',
    tenant_id   bigint                   DEFAULT NULL COMMENT '租户，平台操作为空',
    actor_type  varchar(16)     NOT NULL COMMENT 'PLATFORM_ADMIN/TENANT_MEMBER/SYSTEM/CHANNEL',
    actor_id    bigint unsigned          DEFAULT NULL COMMENT '操作人 ID',
    action      varchar(64)     NOT NULL COMMENT 'TENANT_CREATE/ORDER_PAID/ROLE_ASSIGN/ACCESS_DENIED',
    object_type varchar(32)              DEFAULT NULL COMMENT '对象类型',
    object_id   bigint unsigned          DEFAULT NULL COMMENT '对象 ID',
    before_json json                     DEFAULT NULL COMMENT '变更前快照，脱敏',
    after_json  json                     DEFAULT NULL COMMENT '变更后快照，脱敏',
    result      varchar(16)     NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAIL/DENIED',
    ip          varchar(64)              DEFAULT NULL COMMENT '来源 IP',
    trace_id    varchar(64)              DEFAULT NULL COMMENT '链路 ID',
    remark      varchar(512)             DEFAULT NULL COMMENT '说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_tenant_time (tenant_id, create_time),
    KEY idx_actor_time (actor_type, actor_id, create_time),
    KEY idx_action (action, create_time),
    KEY idx_trace (trace_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='操作/审计/登录一本账（只追加）';

-- F2 事务消息 outbox：与业务同库同事务，定时投递 MQ
CREATE TABLE outbox_event (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    event_id       varchar(64)     NOT NULL COMMENT '全局事件 ID（雪花），MQ 消息头与消费幂等键',
    tenant_id      bigint                   DEFAULT NULL COMMENT '租户',
    aggregate_type varchar(32)     NOT NULL COMMENT '聚合类型 ORDER/TASK/TICKET/DOC/CHAT',
    aggregate_id   varchar(64)     NOT NULL COMMENT '聚合 ID，同一聚合的事件按它保序',
    event_type     varchar(64)     NOT NULL COMMENT '事件类型，如 TASK_SUBMITTED',
    routing_key    varchar(96)     NOT NULL COMMENT '投递路由键 {domain}.{aggregate}.{event}',
    payload        json            NOT NULL COMMENT '事件负载，不含大字段与二进制',
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待投 / SENT 已投 / FAILED 可重试 / DEAD 重试耗尽进死信',
    retry_count    int             NOT NULL DEFAULT 0 COMMENT '已重试次数，≥5 转 DEAD',
    next_retry_at  datetime                 DEFAULT NULL COMMENT '下次重试时间，指数退避',
    sent_at        datetime                 DEFAULT NULL COMMENT '成功投递时间',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_id (event_id),
    KEY idx_status_retry (status, next_retry_at),
    KEY idx_aggregate (aggregate_type, aggregate_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='事务消息 outbox';

-- F3 站内通知：event_id 幂等，接收人维度去重
CREATE TABLE notification (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    event_id     varchar(64)     NOT NULL COMMENT '事件 ID，消费幂等键',
    receiver_id  bigint unsigned NOT NULL COMMENT '接收人 tenant_member',
    title        varchar(128)    NOT NULL COMMENT '标题',
    content      varchar(512)             DEFAULT NULL COMMENT '内容',
    channel      varchar(16)     NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP/EMAIL/SMS/WECHAT',
    template_code varchar(64)             DEFAULT NULL COMMENT '模板编码',
    biz_type     varchar(32)              DEFAULT NULL COMMENT '业务类型',
    biz_id       bigint unsigned          DEFAULT NULL COMMENT '业务 ID',
    link_url     varchar(255)             DEFAULT NULL COMMENT '跳转链接',
    read_flag    tinyint         NOT NULL DEFAULT 0 COMMENT '1 已读',
    send_status  varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED/READ',
    sent_at      datetime                 DEFAULT NULL COMMENT '发送时间',
    retry_count  int             NOT NULL DEFAULT 0 COMMENT '重试次数',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_receiver (event_id, receiver_id),
    KEY idx_receiver_read (receiver_id, read_flag),
    KEY idx_send_status (send_status, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='站内通知';

-- F4 导出任务：报表、任务清单、审计、文档库打包、租户数据都走异步导出
-- 大导出不能在请求线程里做，统一落任务表，完成后写通知
CREATE TABLE export_task (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint                   DEFAULT NULL COMMENT '租户，平台级导出为空',
    task_no      varchar(64)     NOT NULL COMMENT '导出单号',
    export_type  varchar(32)     NOT NULL COMMENT 'PROJECT_REPORT/TASK_LIST/MEMBER_LOAD/AUDIT_LOG/WIKI_PACKAGE/TENANT_DATA',
    biz_id       bigint unsigned          DEFAULT NULL COMMENT '业务对象 ID，如 project_id',
    params_json  json                     DEFAULT NULL COMMENT '导出筛选条件',
    format       varchar(16)     NOT NULL DEFAULT 'XLSX' COMMENT 'XLSX/CSV/PDF/ZIP/MD',
    status       varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/EXPIRED',
    file_key     varchar(255)             DEFAULT NULL COMMENT '导出文件对象存储 key',
    file_size    bigint          NOT NULL DEFAULT 0 COMMENT '文件字节数',
    row_count    int             NOT NULL DEFAULT 0 COMMENT '导出行数',
    error_msg    varchar(512)             DEFAULT NULL COMMENT '失败原因',
    requested_by varchar(32)     NOT NULL COMMENT 'PLATFORM_ADMIN/TENANT_MEMBER',
    requester_id bigint unsigned NOT NULL COMMENT '发起人 ID',
    requested_at datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
    finished_at  datetime                 DEFAULT NULL COMMENT '完成时间',
    expire_at    datetime                 DEFAULT NULL COMMENT '文件过期时间，默认 7 天',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_no (task_no),
    KEY idx_tenant_status (tenant_id, status),
    KEY idx_requester (requested_by, requester_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='导出任务';

-- F5 通知模板：邮件/SMS/站内信统一走模板，禁止在代码里拼文案
CREATE TABLE notification_template (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    template_code  varchar(64)     NOT NULL COMMENT '模板编码，如 TASK_ASSIGNED/DUNNING_T3/OFFBOARD_READY',
    template_name  varchar(128)    NOT NULL COMMENT '模板名称',
    scene          varchar(32)     NOT NULL COMMENT '业务场景',
    channel        varchar(16)     NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP/EMAIL/SMS',
    title_tpl      varchar(255)    NOT NULL COMMENT '标题模板，支持 ${var}',
    content_tpl    text            NOT NULL COMMENT '正文模板，支持 ${var}',
    variables_json json                     DEFAULT NULL COMMENT '变量说明',
    status         tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_template_code (template_code, channel),
    KEY idx_scene (scene)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='通知模板';

-- F6 通知偏好：按「成员 × 场景 × 渠道」控制是否接收，退订就落在这里
CREATE TABLE notification_preference (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    member_id   bigint unsigned NOT NULL COMMENT '成员',
    scene       varchar(32)     NOT NULL COMMENT '场景，与模板 scene 对应',
    channel     varchar(16)     NOT NULL COMMENT 'IN_APP/EMAIL/SMS',
    enabled     tinyint         NOT NULL DEFAULT 1 COMMENT '1 接收 0 退订',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_scene_channel (member_id, scene, channel),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='通知偏好与退订';

-- ============================================================================
-- 模块 G · 协作与内容：群聊、上传制品、协作文档
-- ----------------------------------------------------------------------------
-- 两类"文件"资产，别混：
--   project_file  上传制品：Word/Excel/图纸等二进制，不可在线改，版本靠覆盖上传
--   project_doc   在线文档：块结构、多人协同编辑、行内评论，类飞书共享文档
--   attachment    业务附件：挂在任务/评论/工单/发票上，随业务对象生死
-- 前两者都体现为"文件"，但编辑模型与版本语义完全不同
-- ============================================================================

-- G1 项目群聊频道：每个项目一个默认群，可再建话题群
CREATE TABLE chat_channel (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    project_id   bigint unsigned NOT NULL COMMENT '项目',
    channel_code varchar(64)     NOT NULL COMMENT '项目内唯一，默认 group',
    channel_name varchar(64)     NOT NULL COMMENT '频道名称',
    channel_type varchar(16)     NOT NULL DEFAULT 'PROJECT' COMMENT 'PROJECT 项目群 / TOPIC 话题群',
    status       varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/ARCHIVED',
    created_by   bigint unsigned          DEFAULT NULL COMMENT '创建人 tenant_member',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_channel (project_id, channel_code),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目群聊频道';

-- G2 群聊消息：只追加，撤回用 is_deleted 标记
-- 附件与 @ 都存引用，不把文件本体塞进消息
CREATE TABLE chat_message (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id      bigint          NOT NULL COMMENT '租户',
    project_id     bigint unsigned NOT NULL COMMENT '项目，冗余用于按项目检索',
    channel_id     bigint unsigned NOT NULL COMMENT '频道',
    sender_id      bigint unsigned NOT NULL COMMENT '发送人 tenant_member',
    msg_type       varchar(16)     NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/IMAGE/FILE/SYSTEM',
    content        text                     COMMENT '文本内容；文件消息为空',
    attachment_id  bigint unsigned          DEFAULT NULL COMMENT '附件，指向 attachment',
    reply_to_id    bigint unsigned          DEFAULT NULL COMMENT '引用回复的消息',
    mention_json   json                     DEFAULT NULL COMMENT '@ 的成员 ID 数组',
    client_msg_id  varchar(64)              DEFAULT NULL COMMENT '客户端生成的幂等键，弱网重发靠它去重',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '1 已撤回',
    PRIMARY KEY (id),
    UNIQUE KEY uk_client_msg (channel_id, client_msg_id) COMMENT '同一频道内客户端消息 ID 唯一，重复投递被挡',
    KEY idx_channel_id (channel_id, id),
    KEY idx_project_time (project_id, create_time),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='群聊消息';

-- G3 已读游标：只记「读到哪条」，未读数用 COUNT 实时算，不做冗余计数
CREATE TABLE chat_read_cursor (
    id                  bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id           bigint          NOT NULL COMMENT '租户',
    channel_id          bigint unsigned NOT NULL COMMENT '频道',
    member_id           bigint unsigned NOT NULL COMMENT '成员',
    last_read_message_id bigint unsigned         DEFAULT NULL COMMENT '已读到的最大消息 ID',
    last_read_at        datetime                 DEFAULT NULL COMMENT '最后阅读时间',
    create_time         datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_member (channel_id, member_id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='群聊已读游标';

-- G4 项目目录：树形，parent_id = 0 为根
CREATE TABLE project_folder (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父目录，0 为根',
    folder_name varchar(128)    NOT NULL COMMENT '目录名',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序',
    created_by  bigint unsigned          DEFAULT NULL COMMENT '创建人 tenant_member',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_folder_name (project_id, parent_id, folder_name),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目文件目录';

-- G5 项目文件：指向当前版本，历史版本在 G6
CREATE TABLE project_file (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    folder_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '所在目录，0 为根',
    file_name   varchar(255)    NOT NULL COMMENT '文件名，含扩展名',
    file_ext    varchar(32)              DEFAULT NULL COMMENT '扩展名，小写',
    mime_type   varchar(128)             DEFAULT NULL COMMENT 'MIME 类型',
    file_size   bigint          NOT NULL DEFAULT 0 COMMENT '字节数',
    file_hash   char(64)                 DEFAULT NULL COMMENT '内容 SHA-256，秒传与去重依据',
    storage_key varchar(255)             DEFAULT NULL COMMENT '当前版本对象存储 key',
    version_no  int             NOT NULL DEFAULT 1 COMMENT '当前版本号',
    uploader_id bigint unsigned          DEFAULT NULL COMMENT '最后上传人',
    status      varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/ARCHIVED',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_file_name (project_id, folder_id, file_name),
    KEY idx_project_status (project_id, status),
    KEY idx_hash (project_id, file_hash) COMMENT '秒传：同项目内同哈希直接复用对象',
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目文件（当前版本）';

-- G6 文件历史版本：覆盖上传时新增一行，旧版本可下载与回滚
CREATE TABLE project_file_version (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    file_id     bigint unsigned NOT NULL COMMENT '文件',
    version_no  int             NOT NULL COMMENT '版本号，从 1 递增',
    storage_key varchar(255)    NOT NULL COMMENT '该版本对象存储 key',
    file_size   bigint          NOT NULL DEFAULT 0 COMMENT '该版本字节数',
    file_hash   char(64)                 DEFAULT NULL COMMENT '该版本内容 SHA-256',
    uploader_id bigint unsigned          DEFAULT NULL COMMENT '上传人',
    change_note varchar(255)             DEFAULT NULL COMMENT '本次变更说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_file_version (file_id, version_no),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目文件历史版本';

-- G7 项目文档：树形，块结构为主存；Markdown/HTML 都是派生，可重建
CREATE TABLE project_doc (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目，一个项目一套文档库',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父页面，0 为根',
    title       varchar(200)    NOT NULL COMMENT '文档标题',
    content_json json                     COMMENT '块结构（ProseMirror/Tiptap 文档模型），协同编辑的唯一真相',
    content_md  mediumtext                COMMENT '纯文本派生：供全文检索、导出 Markdown 与版本 diff，由服务端生成',
    content_html mediumtext               COMMENT '渲染后的 HTML，缓存用，可重建',
    status      varchar(16)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/ARCHIVED',
    version_no  int             NOT NULL DEFAULT 1 COMMENT '当前版本号',
    editor_id   bigint unsigned          DEFAULT NULL COMMENT '最后编辑人',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '同级排序',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_doc_title (project_id, parent_id, title),
    KEY idx_project_status (project_id, status),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目协作文档';

-- G8 文档历史版本：发布时留一版，支持行级 diff 与回滚
CREATE TABLE project_doc_version (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    doc_id      bigint unsigned NOT NULL COMMENT '文档',
    version_no  int             NOT NULL COMMENT '版本号',
    title       varchar(200)    NOT NULL COMMENT '当时的标题',
    content_json json                    COMMENT '当时的块结构，回滚与 diff 的依据',
    content_md  mediumtext                COMMENT '当时的纯文本派生，供导出与检索',
    editor_id   bigint unsigned          DEFAULT NULL COMMENT '编辑人',
    change_note varchar(255)             DEFAULT NULL COMMENT '变更说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '保存时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_doc_version (doc_id, version_no),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目文档历史版本';

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- 建表完成：共 81 张表
--   模块 A 10 张 / 模块 B 13 张 / 模块 C 23 张 / 模块 D 16 张
--   模块 E 4 张 / 模块 F 6 张 / 模块 G 9 张
-- 下一步：
--   1) 执行 03-seed.sql 灌入权限目录、角色、菜单与演示数据
--   2) 执行 02-verify.sql 逐项校验（期望全部 PASS）
-- ============================================================================
