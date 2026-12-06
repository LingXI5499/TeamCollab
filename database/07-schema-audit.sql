-- 07-schema-audit.sql
-- 操作审计
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS operation_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       DEFAULT NULL,
    user_id    BIGINT       DEFAULT NULL,
    user_type  VARCHAR(16)  DEFAULT NULL,
    username   VARCHAR(64)  DEFAULT NULL,
    module     VARCHAR(64)  DEFAULT NULL,
    action     VARCHAR(64)  DEFAULT NULL,
    target     VARCHAR(128) DEFAULT NULL,
    detail     TEXT         DEFAULT NULL,
    ip         VARCHAR(64)  DEFAULT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_operation_tenant (tenant_id, created_at),
    KEY idx_operation_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';
