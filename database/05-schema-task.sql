-- 05-schema-task.sql
-- 任务、协作人、评论、任务日志
USE teamtask;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS task (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    tenant_id    BIGINT       NOT NULL,
    project_id   BIGINT       NOT NULL,
    title        VARCHAR(200) NOT NULL,
    description  TEXT         DEFAULT NULL,
    priority     VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM' COMMENT 'HIGH/MEDIUM/LOW',
    status       VARCHAR(20)  NOT NULL DEFAULT 'NOT_STARTED' COMMENT 'NOT_STARTED/IN_PROGRESS/OVERDUE/DONE/ARCHIVED',
    assignee_id  BIGINT       DEFAULT NULL,
    creator_id   BIGINT       DEFAULT NULL,
    start_date   DATE         DEFAULT NULL,
    due_date     DATE         DEFAULT NULL,
    completed_at DATETIME     DEFAULT NULL,
    archived_at  DATETIME     DEFAULT NULL,
    sort         INT          NOT NULL DEFAULT 0,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_task_project_status (tenant_id, project_id, status),
    KEY idx_task_assignee_status (tenant_id, assignee_id, status),
    KEY idx_task_due (tenant_id, due_date),
    CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES project (id),
    CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id) REFERENCES tenant_user (id),
    CONSTRAINT fk_task_creator FOREIGN KEY (creator_id) REFERENCES tenant_user (id),
    CONSTRAINT chk_task_status CHECK (status IN ('NOT_STARTED','IN_PROGRESS','OVERDUE','DONE','ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务';

CREATE TABLE IF NOT EXISTS task_collaborator (
    id        BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    task_id   BIGINT NOT NULL,
    user_id   BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_collab (task_id, user_id),
    KEY idx_collab_user (tenant_id, user_id),
    CONSTRAINT fk_collab_task FOREIGN KEY (task_id) REFERENCES task (id),
    CONSTRAINT fk_collab_user FOREIGN KEY (user_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务协作人';

CREATE TABLE IF NOT EXISTS task_comment (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT   NOT NULL,
    task_id    BIGINT   NOT NULL,
    user_id    BIGINT   NOT NULL,
    content    TEXT     NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_comment_task (task_id, created_at),
    CONSTRAINT fk_comment_task FOREIGN KEY (task_id) REFERENCES task (id),
    CONSTRAINT fk_comment_user FOREIGN KEY (user_id) REFERENCES tenant_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务评论';

CREATE TABLE IF NOT EXISTS task_log (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id   BIGINT      NOT NULL,
    task_id     BIGINT      NOT NULL,
    action      VARCHAR(32) NOT NULL COMMENT 'CREATE/ASSIGN/START/COMPLETE/ARCHIVE/UPDATE',
    from_status VARCHAR(20) DEFAULT NULL,
    to_status   VARCHAR(20) DEFAULT NULL,
    operator_id BIGINT      DEFAULT NULL,
    remark      VARCHAR(500) DEFAULT NULL,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_task_log_task (task_id, created_at),
    CONSTRAINT fk_task_log_task FOREIGN KEY (task_id) REFERENCES task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务日志';
