-- 06-schema-collab.sql
-- 群聊、资料库、过程总结、通知
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS chat_channel (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    project_id BIGINT       DEFAULT NULL COMMENT '项目群为空则不是项目群',
    type       VARCHAR(16)  NOT NULL DEFAULT 'PROJECT' COMMENT 'TENANT/PROJECT',
    name       VARCHAR(128) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_channel_tenant (tenant_id, type),
    KEY idx_channel_project (project_id),
    CONSTRAINT fk_channel_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='群聊频道';

CREATE TABLE IF NOT EXISTS chat_channel_member (
    id           BIGINT   NOT NULL AUTO_INCREMENT,
    tenant_id    BIGINT   NOT NULL,
    channel_id   BIGINT   NOT NULL,
    user_id      BIGINT   NOT NULL,
    last_read_at DATETIME DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_member (channel_id, user_id),
    KEY idx_channel_member_user (tenant_id, user_id),
    CONSTRAINT fk_channel_member_channel FOREIGN KEY (channel_id) REFERENCES chat_channel (id),
    CONSTRAINT fk_channel_member_user FOREIGN KEY (user_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='群聊成员';

CREATE TABLE IF NOT EXISTS chat_message (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT      NOT NULL,
    channel_id BIGINT      NOT NULL,
    sender_id  BIGINT      NOT NULL,
    content    TEXT        NOT NULL,
    msg_type   VARCHAR(16) NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/FILE/SYSTEM',
    file_id    BIGINT      DEFAULT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_message_channel (channel_id, id),
    CONSTRAINT fk_message_channel FOREIGN KEY (channel_id) REFERENCES chat_channel (id),
    CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='群聊消息';

CREATE TABLE IF NOT EXISTS project_folder (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    project_id BIGINT       NOT NULL,
    parent_id  BIGINT       DEFAULT NULL,
    name       VARCHAR(128) NOT NULL,
    created_by BIGINT       DEFAULT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_folder_project (tenant_id, project_id, parent_id),
    CONSTRAINT fk_folder_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目资料目录';

CREATE TABLE IF NOT EXISTS project_file (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id   BIGINT       NOT NULL,
    project_id  BIGINT       NOT NULL,
    folder_id   BIGINT       DEFAULT NULL,
    name        VARCHAR(255) NOT NULL,
    path        VARCHAR(500) NOT NULL,
    size        BIGINT       NOT NULL DEFAULT 0,
    mime_type   VARCHAR(128) DEFAULT NULL,
    uploader_id BIGINT       DEFAULT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_file_project (tenant_id, project_id, folder_id),
    CONSTRAINT fk_file_project FOREIGN KEY (project_id) REFERENCES project (id),
    CONSTRAINT fk_file_folder FOREIGN KEY (folder_id) REFERENCES project_folder (id),
    CONSTRAINT fk_file_uploader FOREIGN KEY (uploader_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目资料文件';

CREATE TABLE IF NOT EXISTS project_summary (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    project_id BIGINT       NOT NULL,
    title      VARCHAR(200) NOT NULL,
    content    LONGTEXT     DEFAULT NULL COMMENT '过程性资料总结',
    author_id  BIGINT       DEFAULT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_summary_project (tenant_id, project_id, created_at),
    CONSTRAINT fk_summary_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='过程性资料总结';

CREATE TABLE IF NOT EXISTS notification (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT       NOT NULL,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(32)  NOT NULL DEFAULT 'SYSTEM',
    title      VARCHAR(200) NOT NULL,
    content    VARCHAR(500) DEFAULT NULL,
    biz_type   VARCHAR(32)  DEFAULT NULL,
    biz_id     BIGINT       DEFAULT NULL,
    is_read    TINYINT(1)   NOT NULL DEFAULT 0,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notification_user (tenant_id, user_id, is_read, created_at),
    CONSTRAINT fk_notification_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知';
