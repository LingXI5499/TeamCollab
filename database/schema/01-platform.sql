-- ============================================================
-- 01 平台域
-- 平台级表：不含 tenant_id，租户拦截器需在 ignore-tables 中忽略
-- 只有 1 个平台超级管理员（唯一索引保证）
-- ============================================================

-- 平台账号
CREATE TABLE platform_admin (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    varchar(64)     NOT NULL COMMENT '登录名',
    password    varchar(100)    NOT NULL COMMENT 'BCrypt 密码',
    real_name   varchar(64)     NOT NULL COMMENT '姓名',
    email       varchar(128)             DEFAULT NULL COMMENT '邮箱',
    phone       varchar(32)              DEFAULT NULL COMMENT '手机号',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台账号';

-- 平台角色：超管唯一，其余可多个账号
CREATE TABLE platform_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码，如 PLATFORM_SUPER_ADMIN',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    is_unique   tinyint         NOT NULL DEFAULT 0 COMMENT '1 表示全平台唯一，如超管',
    data_scope  varchar(32)     NOT NULL DEFAULT 'ALL' COMMENT '数据范围：ALL / TENANT_META / FINANCE',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark      varchar(255)             DEFAULT NULL COMMENT '说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色';

-- 平台权限点：menu / button / api / data 四类
CREATE TABLE platform_permission (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    perm_code   varchar(96)     NOT NULL COMMENT '权限标识，如 platform:tenant:create',
    perm_name   varchar(64)     NOT NULL COMMENT '权限名称',
    perm_type   varchar(16)     NOT NULL COMMENT 'MENU / BUTTON / API / DATA',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父权限，0 为根',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台权限点';

-- 平台菜单：只控制导航，接口仍按权限校验
CREATE TABLE platform_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父菜单，0 为根',
    menu_name   varchar(64)     NOT NULL COMMENT '菜单名称',
    route_path  varchar(128)    NOT NULL COMMENT '前端路由',
    perm_code   varchar(96)              DEFAULT NULL COMMENT '绑定权限标识',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序，越小越前',
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台菜单';

-- 平台账号 ↔ 平台角色
CREATE TABLE platform_admin_role (
    id         bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    admin_id   bigint unsigned NOT NULL COMMENT '平台账号',
    role_id    bigint unsigned NOT NULL COMMENT '平台角色',
    create_time datetime       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_role (admin_id, role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台账号角色关联';

-- 平台角色 ↔ 权限
CREATE TABLE platform_role_permission (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id       bigint unsigned NOT NULL COMMENT '平台角色',
    permission_id bigint unsigned NOT NULL COMMENT '平台权限点',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色权限关联';

-- 平台角色 ↔ 菜单
CREATE TABLE platform_role_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id     bigint unsigned NOT NULL COMMENT '平台角色',
    menu_id     bigint unsigned NOT NULL COMMENT '平台菜单',
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='平台角色菜单关联';

-- 套餐：平台定价，租户订阅
CREATE TABLE package_plan (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    plan_code     varchar(32)     NOT NULL COMMENT '套餐编码 Starter/Team/Business/Enterprise',
    plan_name     varchar(64)     NOT NULL COMMENT '套餐名称',
    monthly_price decimal(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '月价',
    year_discount decimal(4, 2)   NOT NULL DEFAULT 0.80 COMMENT '年付折扣',
    seat_limit    int             NOT NULL DEFAULT 3 COMMENT '席位上限',
    project_limit int             NOT NULL DEFAULT 5 COMMENT '项目上限',
    audit_days    int             NOT NULL DEFAULT 90 COMMENT '审计保留天数',
    custom_role_limit int         NOT NULL DEFAULT 2 COMMENT '自定义项目角色上限，-1 不限',
    status        tinyint         NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_plan_code (plan_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='套餐';

-- 订阅订单：状态机见 prototype/admin.html 订单与财务
CREATE TABLE subscription_order (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no      varchar(64)     NOT NULL COMMENT '订单号',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    order_type    varchar(32)     NOT NULL COMMENT 'NEW / RENEW / SEAT_EXPAND',
    plan_code     varchar(32)     NOT NULL COMMENT '套餐编码',
    seat_count    int             NOT NULL DEFAULT 0 COMMENT '席位数量',
    amount        decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '订单金额',
    channel       varchar(32)              DEFAULT NULL COMMENT 'WECHAT / ALIPAY / BANK / FREE',
    trade_no      varchar(96)              DEFAULT NULL COMMENT '渠道流水号',
    status        varchar(24)     NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/PENDING/PAID/EFFECTIVE/REFUNDING/REFUNDED/CLOSED',
    subtotal      decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '小计：原价×数量',
    discount      decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '套餐/年付折扣，退款需扣回',
    coupon_amount decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '优惠券抵扣，退款不退',
    payable_amount decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '应付=小计-折扣-券抵扣，服务端重算',
    paid_time     datetime                 DEFAULT NULL COMMENT '支付时间',
    period_start  date                     DEFAULT NULL COMMENT '服务期开始',
    period_end    date                     DEFAULT NULL COMMENT '服务期结束',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_tenant (tenant_id),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订阅订单';

-- 支付回调流水：幂等靠 trade_no 唯一
CREATE TABLE payment_notify (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no    varchar(64)     NOT NULL COMMENT '订单号',
    channel     varchar(32)     NOT NULL COMMENT '支付渠道',
    trade_no    varchar(96)     NOT NULL COMMENT '渠道流水号，幂等键',
    raw_body    text                     COMMENT '原始报文',
    verify_pass tinyint         NOT NULL DEFAULT 0 COMMENT '1 验签通过',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade (channel, trade_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='支付回调流水';

-- 退款单：状态机 APPLIED/REVIEWING/APPROVED/REFUNDING/REFUNDED/REJECTED/FAILED
-- 客服初审与财务复核必须是两个不同账号，申请人与审批人不能相同
CREATE TABLE refund_order (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no     varchar(64)     NOT NULL COMMENT '退款单号',
    order_no      varchar(64)     NOT NULL COMMENT '关联订阅订单',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    amount        decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '申请退款金额',
    refund_amount decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '折算后应退金额，服务端重算',
    used_amount   decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '已使用周期折算扣减',
    discount_back decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '年付折扣扣回',
    coupon_amount decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '券抵扣，不退还',
    fee           decimal(12, 2)  NOT NULL DEFAULT 0.00 COMMENT '渠道手续费',
    reason        varchar(255)    NOT NULL COMMENT '退款原因',
    note          varchar(512)             DEFAULT NULL COMMENT '说明与凭证',
    way           varchar(32)     NOT NULL COMMENT 'ORIGINAL 原路退回 / BANK 对公',
    status        varchar(24)     NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED/REVIEWING/APPROVED/REFUNDING/REFUNDED/REJECTED/FAILED',
    applicant_id  bigint unsigned          DEFAULT NULL COMMENT '申请人（租户组长或客服）',
    reviewer_id   bigint unsigned          DEFAULT NULL COMMENT '初审人',
    approver_id   bigint unsigned          DEFAULT NULL COMMENT '财务复核人',
    refund_trade_no varchar(96)            DEFAULT NULL COMMENT '渠道退款流水号',
    applied_time  datetime                 DEFAULT NULL COMMENT '申请时间',
    reviewed_time datetime                 DEFAULT NULL COMMENT '初审时间',
    approved_time datetime                 DEFAULT NULL COMMENT '复核时间',
    refunded_time datetime                 DEFAULT NULL COMMENT '渠道退款成功时间',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '驳回/失败原因',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_order (order_no),
    KEY idx_status (status),
    CONSTRAINT chk_refund_separation CHECK (applicant_id IS NULL OR reviewer_id IS NULL OR applicant_id <> reviewer_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款单';

-- 退款回调流水：按 (channel, refund_trade_no) 唯一键做幂等
CREATE TABLE refund_notify (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no   varchar(64)     NOT NULL COMMENT '退款单号',
    channel     varchar(32)     NOT NULL COMMENT '支付渠道',
    refund_trade_no varchar(96) NOT NULL COMMENT '渠道退款流水号，幂等键',
    raw_body    text                     COMMENT '原始报文',
    verify_pass tinyint         NOT NULL DEFAULT 0 COMMENT '1 验签通过',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_refund_trade (channel, refund_trade_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='退款回调流水';

-- 发票
CREATE TABLE invoice (
    id           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    bigint          NOT NULL COMMENT '租户',
    order_no     varchar(64)     NOT NULL COMMENT '订单号',
    invoice_type varchar(16)     NOT NULL COMMENT 'NORMAL 普票 / SPECIAL 专票',
    title        varchar(128)    NOT NULL COMMENT '抬头',
    tax_no       varchar(64)              DEFAULT NULL COMMENT '税号',
    amount       decimal(12, 2)  NOT NULL COMMENT '金额',
    status       varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ISSUED/VOID',
    issued_time  datetime                 DEFAULT NULL COMMENT '开具时间',
    create_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_tenant (tenant_id),
    KEY idx_order (order_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='发票';
