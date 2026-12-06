-- 03-schema-billing.sql
-- 套餐、订单、订阅、支付、退款
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS tenant_package (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    code             VARCHAR(32)   NOT NULL,
    name             VARCHAR(64)   NOT NULL,
    price_month      DECIMAL(10,2) NOT NULL DEFAULT 0,
    price_year       DECIMAL(10,2) NOT NULL DEFAULT 0,
    seat_limit       INT           NOT NULL DEFAULT 5,
    project_limit    INT           NOT NULL DEFAULT 3,
    storage_limit_mb INT           NOT NULL DEFAULT 1024,
    description      VARCHAR(500)  DEFAULT NULL,
    status           TINYINT       NOT NULL DEFAULT 1,
    sort             INT           NOT NULL DEFAULT 0,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_package_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='套餐';

CREATE TABLE IF NOT EXISTS tenant_order (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(40)   NOT NULL,
    tenant_id     BIGINT        NOT NULL,
    package_id    BIGINT        NOT NULL,
    package_name  VARCHAR(64)   NOT NULL,
    billing_cycle VARCHAR(16)   NOT NULL COMMENT 'MONTH/YEAR',
    amount        DECIMAL(10,2) NOT NULL DEFAULT 0,
    status        VARCHAR(16)   NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/PAID/ACTIVE/REFUNDING/REFUNDED/CLOSED',
    paid_at       DATETIME      DEFAULT NULL,
    activated_at  DATETIME      DEFAULT NULL,
    remark        VARCHAR(500)  DEFAULT NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_order_tenant (tenant_id, created_at),
    KEY idx_order_status (status),
    CONSTRAINT fk_order_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id),
    CONSTRAINT fk_order_package FOREIGN KEY (package_id) REFERENCES tenant_package (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户订单';

CREATE TABLE IF NOT EXISTS tenant_subscription (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id     BIGINT      NOT NULL,
    package_id    BIGINT      DEFAULT NULL,
    order_id      BIGINT      DEFAULT NULL,
    status        VARCHAR(16) NOT NULL COMMENT 'TRIAL/ACTIVE/EXPIRED/CANCELLED',
    start_at      DATETIME    NOT NULL,
    end_at        DATETIME    NOT NULL,
    seat_limit    INT         NOT NULL DEFAULT 5,
    project_limit INT         NOT NULL DEFAULT 3,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_sub_tenant (tenant_id, status),
    KEY idx_sub_end (end_at),
    CONSTRAINT fk_sub_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id),
    CONSTRAINT fk_sub_order FOREIGN KEY (order_id) REFERENCES tenant_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户订阅';

CREATE TABLE IF NOT EXISTS payment_record (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    order_id       BIGINT        NOT NULL,
    order_no       VARCHAR(40)   NOT NULL,
    tenant_id      BIGINT        NOT NULL,
    channel        VARCHAR(32)   NOT NULL COMMENT 'MOCK/WECHAT/ALIPAY',
    amount         DECIMAL(10,2) NOT NULL DEFAULT 0,
    transaction_no VARCHAR(64)   NOT NULL,
    status         VARCHAR(16)   NOT NULL DEFAULT 'SUCCESS',
    paid_at        DATETIME      DEFAULT NULL,
    raw_payload    TEXT          DEFAULT NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_txn (transaction_no),
    KEY idx_payment_order (order_id),
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES tenant_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付记录';

CREATE TABLE IF NOT EXISTS refund_record (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    refund_no    VARCHAR(40)   NOT NULL,
    order_id     BIGINT        NOT NULL,
    order_no     VARCHAR(40)   NOT NULL,
    tenant_id    BIGINT        NOT NULL,
    amount       DECIMAL(10,2) NOT NULL DEFAULT 0,
    reason       VARCHAR(500)  DEFAULT NULL,
    status       VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/REFUNDED',
    apply_user_id BIGINT       DEFAULT NULL,
    audit_user_id BIGINT       DEFAULT NULL,
    audit_remark VARCHAR(500)  DEFAULT NULL,
    refunded_at  DATETIME      DEFAULT NULL,
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_refund_tenant (tenant_id, created_at),
    KEY idx_refund_status (status),
    CONSTRAINT fk_refund_order FOREIGN KEY (order_id) REFERENCES tenant_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退款记录';
