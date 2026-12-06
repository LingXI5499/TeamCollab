-- 04-schema-project.sql
-- 项目与项目成员
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS project (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id       BIGINT       NOT NULL,
    name            VARCHAR(128) NOT NULL,
    code            VARCHAR(64)  DEFAULT NULL,
    description     TEXT         DEFAULT NULL,
    project_type    VARCHAR(64)  DEFAULT NULL COMMENT '字典值，自定义项目类型',
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'PLANNING/ACTIVE/COMPLETED/ARCHIVED',
    owner_id        BIGINT       DEFAULT NULL COMMENT '项目负责人',
    start_date      DATE         DEFAULT NULL,
    end_date        DATE         DEFAULT NULL,
    chat_channel_id BIGINT       DEFAULT NULL COMMENT '自动关联的项目群聊',
    root_folder_id  BIGINT       DEFAULT NULL COMMENT '自动关联的资料库根目录',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_code (tenant_id, code),
    KEY idx_project_tenant_status (tenant_id, status),
    KEY idx_project_owner (tenant_id, owner_id),
    CONSTRAINT fk_project_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id),
    CONSTRAINT fk_project_owner FOREIGN KEY (owner_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目';

CREATE TABLE IF NOT EXISTS project_member (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id    BIGINT      NOT NULL,
    project_id   BIGINT      NOT NULL,
    user_id      BIGINT      NOT NULL,
    project_role VARCHAR(64) DEFAULT NULL COMMENT '项目内角色，自定义',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_member (project_id, user_id),
    KEY idx_pm_user (tenant_id, user_id),
    CONSTRAINT fk_pm_project FOREIGN KEY (project_id) REFERENCES project (id),
    CONSTRAINT fk_pm_user FOREIGN KEY (user_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目成员';
