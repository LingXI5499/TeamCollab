-- ============================================================
-- 03 项目域（项目级 RBAC 核心）
-- 角色 / 权限 / 菜单都挂在 project 下，不同项目互不影响
-- 模板由平台维护，团队建项目时选用，项目内可裁剪
-- ============================================================

-- 项目
CREATE TABLE project (
    id               bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id        bigint          NOT NULL COMMENT '租户',
    project_name     varchar(128)    NOT NULL COMMENT '项目名称',
    template_id      bigint unsigned          DEFAULT NULL COMMENT '来源模板',
    template_version int             NOT NULL DEFAULT 1 COMMENT '建项目时的模板版本，用于差异对比',
    industry         varchar(32)              DEFAULT NULL COMMENT '行业',
    owner_member_id  bigint unsigned          DEFAULT NULL COMMENT '项目负责人',
    status           varchar(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    customized       tinyint         NOT NULL DEFAULT 0 COMMENT '1 已在项目内改过角色/权限/菜单',
    create_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted       tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_tenant (tenant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目';

-- 项目申请：成员用 project:apply 发起，组长/管理员审批，审批通过才建项目
-- 申请人与审批人不能相同；审批通过后服务端建项目并把申请人设为项目负责人
CREATE TABLE project_apply (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    apply_no      varchar(64)     NOT NULL COMMENT '申请单号',
    project_name  varchar(128)    NOT NULL COMMENT '拟建项目名称',
    goal          varchar(512)    NOT NULL COMMENT '项目目标，必填',
    template_id   bigint unsigned          DEFAULT NULL COMMENT '选用模板',
    member_ids    varchar(512)             DEFAULT NULL COMMENT '预招募成员ID列表，逗号分隔',
    applicant_id  bigint unsigned NOT NULL COMMENT '申请人（成员/负责人）',
    approver_id   bigint unsigned          DEFAULT NULL COMMENT '审批人（组长/管理员）',
    status        varchar(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    reject_reason varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    project_id    bigint unsigned          DEFAULT NULL COMMENT '审批通过后生成的项目',
    apply_time    datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approve_time  datetime                 DEFAULT NULL COMMENT '审批时间',
    create_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_no (apply_no),
    KEY idx_tenant_status (tenant_id, status),
    CONSTRAINT chk_apply_separation CHECK (approver_id IS NULL OR approver_id <> applicant_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目申请单';

-- 项目模板（平台级，只读下发）
CREATE TABLE project_template (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tmpl_code   varchar(32)     NOT NULL COMMENT '模板编码 SOFTWARE/ENGINEERING/LEGAL/ECONOMIC/THESIS/CUSTOM',
    tmpl_name   varchar(64)     NOT NULL COMMENT '模板名称',
    version     int             NOT NULL DEFAULT 1 COMMENT '版本号',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tmpl_code_version (tmpl_code, version)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目模板';

-- 模板预置角色
CREATE TABLE template_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    template_id bigint unsigned NOT NULL COMMENT '模板',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码，如 PROJECT_LEAD',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    remark      varchar(255)             DEFAULT NULL COMMENT '职责说明',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tmpl_role (template_id, role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='模板预置角色';

-- 项目角色实例：编码在 (tenant_id, project_id) 内唯一
CREATE TABLE project_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    role_code   varchar(64)     NOT NULL COMMENT '角色编码',
    role_name   varchar(64)     NOT NULL COMMENT '角色名称',
    role_type   varchar(16)     NOT NULL DEFAULT 'BUILTIN' COMMENT 'BUILTIN 内置 / CUSTOM 自定义',
    data_scope  varchar(32)     NOT NULL DEFAULT 'PROJECT' COMMENT '数据范围，固定 PROJECT',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark      varchar(255)             DEFAULT NULL COMMENT '职责说明',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_role_code (tenant_id, project_id, role_code),
    KEY idx_project (project_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色';

-- 项目权限点：每个项目可以有自己的一套
CREATE TABLE project_permission (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    perm_code   varchar(96)     NOT NULL COMMENT '权限标识，如 task:verify',
    perm_name   varchar(64)     NOT NULL COMMENT '权限名称',
    perm_type   varchar(16)     NOT NULL COMMENT 'MENU / BUTTON / API / DATA',
    perm_group  varchar(32)              DEFAULT NULL COMMENT '分组：team / project / plan / billing',
    status      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_perm_code (tenant_id, project_id, perm_code),
    KEY idx_project (project_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目权限点';

-- 项目菜单：只控制导航
CREATE TABLE project_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    parent_id   bigint unsigned NOT NULL DEFAULT 0 COMMENT '父菜单',
    menu_name   varchar(64)     NOT NULL COMMENT '菜单名称',
    route_path  varchar(128)    NOT NULL COMMENT '前端路由',
    perm_code   varchar(96)              DEFAULT NULL COMMENT '绑定权限标识',
    sort_no     int             NOT NULL DEFAULT 100 COMMENT '排序',
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_project (project_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目菜单';

-- 项目角色 ↔ 权限
CREATE TABLE project_role_permission (
    id            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id     bigint          NOT NULL COMMENT '租户',
    project_id    bigint unsigned NOT NULL COMMENT '项目',
    role_id       bigint unsigned NOT NULL COMMENT '项目角色',
    permission_id bigint unsigned NOT NULL COMMENT '项目权限点',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色权限关联';

-- 项目角色 ↔ 菜单
CREATE TABLE project_role_menu (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    role_id     bigint unsigned NOT NULL COMMENT '项目角色',
    menu_id     bigint unsigned NOT NULL COMMENT '项目菜单',
    visible     tinyint         NOT NULL DEFAULT 1 COMMENT '1 可见 0 隐藏',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='项目角色菜单关联';

-- 成员在项目中的角色：一人多项目多角色
CREATE TABLE project_member_role (
    id          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id   bigint          NOT NULL COMMENT '租户',
    project_id  bigint unsigned NOT NULL COMMENT '项目',
    member_id   bigint unsigned NOT NULL COMMENT '团队成员',
    role_id     bigint unsigned NOT NULL COMMENT '项目角色',
    create_time datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_member_role (project_id, member_id, role_id),
    KEY idx_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='成员项目角色关联';
