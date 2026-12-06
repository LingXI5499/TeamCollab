-- 02-schema-org-dict.sql
-- 部门、岗位、字典
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS department (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    name       VARCHAR(64)  NOT NULL,
    parent_id  BIGINT       DEFAULT NULL,
    sort       INT          NOT NULL DEFAULT 0,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_dept_tenant (tenant_id, parent_id),
    CONSTRAINT fk_dept_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='部门';

CREATE TABLE IF NOT EXISTS position (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    name       VARCHAR(64)  NOT NULL,
    sort       INT          NOT NULL DEFAULT 0,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_position_tenant (tenant_id),
    CONSTRAINT fk_position_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位';

CREATE TABLE IF NOT EXISTS dict_type (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id   BIGINT       NOT NULL,
    code        VARCHAR(64)  NOT NULL COMMENT '字典编码',
    name        VARCHAR(64)  NOT NULL COMMENT '字典名称',
    system_flag TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否系统内置',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_type (tenant_id, code),
    CONSTRAINT fk_dict_type_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型';

CREATE TABLE IF NOT EXISTS dict_item (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    type_id    BIGINT       NOT NULL,
    label      VARCHAR(64)  NOT NULL,
    value      VARCHAR(64)  NOT NULL,
    sort       INT          NOT NULL DEFAULT 0,
    status     TINYINT      NOT NULL DEFAULT 1,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_dict_item_type (type_id, sort),
    KEY idx_dict_item_tenant (tenant_id),
    CONSTRAINT fk_dict_item_type FOREIGN KEY (type_id) REFERENCES dict_type (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典项';
