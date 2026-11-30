-- ============================================================
-- 02 租户域
-- 一个团队 = 一个租户；所有业务表带 tenant_id
-- 团队只有 1 个组长（TENANT_OWNER，团队超级管理员）
-- ============================================================

-- 团队（租户）
CREATE TABLE tenant (
    id             bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_code    varchar(32)     NOT NULL COMMENT '租户编号，如 TENANT-001',
    tenant_name    varchar(64)     NOT NULL COMMENT '团队名称',
    industry       varchar(32)              DEFAULT NULL COMMENT '行业',
    plan_code      varchar(32)     NOT NULL DEFAULT 'STARTER' COMMENT '当前套餐',
    seat_limit     int             NOT NULL DEFAULT 3 COMMENT '席位上限',
    seat_used      int             NOT NULL DEFAULT 0 COMMENT '已用席位',
    owner_name     varchar(64)     NOT NULL COMMENT '所有者姓名',
    owner_email    varchar(128)             DEFAULT NULL COMMENT '所有者邮箱',
    owner_phone    varchar(32)              DEFAULT NULL COMMENT '所有者手机',
    lifecycle      tinyint         NOT NULL DEFAULT 1 COMMENT '1 已开通 2 已激活 3 已初始化 4 有项目',
    status         varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACTIVE/TRIAL/WARNING/SUSPENDED',
    trial_end      date                     DEFAULT NULL COMMENT '试用到期',
    renew_date     date                     DEFAULT NULL COMMENT '下次续费日',
    create_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (tenant_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='租户（团队）';

-- 团队成员：团队级身份只有 OWNER / ADMIN / 其余身份在项目内授予
CREATE TABLE tenant_member (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    user_name     varchar(64)     NOT NULL COMMENT '姓名',
    email         varchar(128)    NOT NULL COMMENT '邮箱',
    phone         varchar(32)              DEFAULT NULL COMMENT '手机号',
    password      varchar(100)             DEFAULT NULL COMMENT 'BCrypt 密码',
    team_role     varchar(32)     NOT NULL DEFAULT 'MEMBER' COMMENT '团队级身份：OWNER / ADMIN / MEMBER',
    seat_status   varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / INVITED / DISABLED',
    last_active   datetime                 DEFAULT NULL COMMENT '最近活跃',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_email (tenant_id, email),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='团队成员';

-- 团队内唯一 OWNER：应用层保证 + 该索引兜底（owner_slot 恒为 1）
ALTER TABLE tenant_member
    ADD COLUMN owner_slot tinyint GENERATED ALWAYS AS (IF(team_role = 'OWNER', 1, NULL)) VIRTUAL COMMENT '仅 OWNER 有值，用于唯一约束',
    ADD UNIQUE KEY uk_tenant_owner (tenant_id, owner_slot);
