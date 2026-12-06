-- 01-schema-platform-account.sql
-- 平台账号、租户、租户账号、邀请、登录日志
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS platform_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(64)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    nickname      VARCHAR(64)  NOT NULL COMMENT '昵称',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_platform_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='平台管理员';

CREATE TABLE IF NOT EXISTS tenant (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code             VARCHAR(32)  NOT NULL COMMENT '租户编码，登录用',
    name             VARCHAR(128) NOT NULL COMMENT '企业名称',
    contact_name     VARCHAR(64)  DEFAULT NULL COMMENT '联系人',
    status           VARCHAR(16)  NOT NULL DEFAULT 'TRIAL' COMMENT 'TRIAL/ACTIVE/EXPIRED/DISABLED',
    trial_start_at   DATETIME     DEFAULT NULL COMMENT '试用开始',
    trial_end_at     DATETIME     DEFAULT NULL COMMENT '试用结束',
    seat_limit       INT          NOT NULL DEFAULT 5 COMMENT '席位数',
    project_limit    INT          NOT NULL DEFAULT 3 COMMENT '项目数上限',
    storage_limit_mb INT          NOT NULL DEFAULT 1024 COMMENT '存储上限 MB',
    owner_user_id    BIGINT       DEFAULT NULL COMMENT '所有者账号 ID',
    remark           VARCHAR(500) DEFAULT NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (code),
    KEY idx_tenant_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户';

CREATE TABLE IF NOT EXISTS tenant_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     BIGINT       NOT NULL COMMENT '租户 ID',
    username      VARCHAR(64)  NOT NULL COMMENT '租户内登录名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    nickname      VARCHAR(64)  NOT NULL COMMENT '姓名/昵称',
    role          VARCHAR(16)  NOT NULL DEFAULT 'MEMBER' COMMENT 'OWNER/ADMIN/MEMBER',
    department_id BIGINT       DEFAULT NULL COMMENT '部门',
    position_id   BIGINT       DEFAULT NULL COMMENT '岗位',
    avatar        VARCHAR(255) DEFAULT NULL,
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_username (tenant_id, username),
    KEY idx_tu_tenant_dept (tenant_id, department_id),
    KEY idx_tu_tenant_role (tenant_id, role),
    CONSTRAINT fk_tu_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户成员账号';

CREATE TABLE IF NOT EXISTS tenant_invite (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     BIGINT      NOT NULL COMMENT '租户 ID',
    code          VARCHAR(32) NOT NULL COMMENT '邀请码',
    department_id BIGINT      DEFAULT NULL,
    position_id   BIGINT      DEFAULT NULL,
    role          VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    expires_at    DATETIME    NOT NULL COMMENT '过期时间',
    used_by       BIGINT      DEFAULT NULL COMMENT '使用者用户 ID',
    used_at       DATETIME    DEFAULT NULL,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_invite_code (code),
    KEY idx_invite_tenant (tenant_id),
    CONSTRAINT fk_invite_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户邀请码';

CREATE TABLE IF NOT EXISTS login_log (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT      DEFAULT NULL,
    user_id    BIGINT      DEFAULT NULL,
    user_type  VARCHAR(16) DEFAULT NULL COMMENT 'PLATFORM/TENANT',
    username   VARCHAR(64) DEFAULT NULL,
    ip         VARCHAR(64) DEFAULT NULL,
    success    TINYINT(1)  NOT NULL DEFAULT 1,
    message    VARCHAR(255) DEFAULT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_login_tenant_user (tenant_id, user_id),
    KEY idx_login_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录日志';
