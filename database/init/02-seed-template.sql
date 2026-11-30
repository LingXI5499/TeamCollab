-- ============================================================
-- 项目模板初始化数据
-- 模板只预置 角色 / 权限 / 菜单 骨架 + 阶段与任务类型
-- 团队建项目时选用，项目内可裁剪；模板升级不覆盖已自定义项目
-- ============================================================

-- 六个模板
INSERT INTO project_template (tmpl_code, tmpl_name, version, status)
VALUES ('SOFTWARE', '软件项目', 2, 1),
       ('ENGINEERING', '工程项目', 1, 1),
       ('LEGAL', '法律项目', 1, 1),
       ('ECONOMIC', '经济项目', 1, 1),
       ('THESIS', '期末设计', 1, 1),
       ('CUSTOM', '自定义', 1, 1);

-- 软件项目模板预置角色（对应 team-admin 的「项目级角色」）
INSERT INTO template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
         JOIN (SELECT 'PROJECT_LEAD' AS code, '项目负责人' AS name, '拆分阶段、派任务、验收' AS remark
               UNION ALL
               SELECT 'PROJECT_MEMBER', '项目成员', '领任务、写计划、提交完成条件'
               UNION ALL
               SELECT 'PROJECT_VIEWER', '项目观察员', '只读看板、任务与计划'
               UNION ALL
               SELECT 'QA_LEAD', '测试负责人', '自定义：测试计划、缺陷验收') r
WHERE t.tmpl_code = 'SOFTWARE';

-- 工程项目模板预置角色
INSERT INTO template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
         JOIN (SELECT 'PROJECT_LEAD' AS code, '项目负责人' AS name, '施工组织与验收' AS remark
               UNION ALL
               SELECT 'PROJECT_MEMBER', '项目成员', '现场执行与日报'
               UNION ALL
               SELECT 'PROJECT_VIEWER', '项目观察员', '只读'
               UNION ALL
               SELECT 'SITE_LEAD', '施工负责人', '自定义：现场安全与工序') r
WHERE t.tmpl_code = 'ENGINEERING';

-- 法律项目模板预置角色
INSERT INTO template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
         JOIN (SELECT 'PROJECT_LEAD' AS code, '主办律师' AS name, '案件主办与交付' AS remark
               UNION ALL
               SELECT 'PROJECT_MEMBER', '协办律师', '材料整理与检索'
               UNION ALL
               SELECT 'PROJECT_VIEWER', '客户观察员', '只读进展') r
WHERE t.tmpl_code = 'LEGAL';

-- 经济项目模板预置角色
INSERT INTO template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
         JOIN (SELECT 'PROJECT_LEAD' AS code, '研究负责人' AS name, '选题与结论' AS remark
               UNION ALL
               SELECT 'PROJECT_MEMBER', '研究员', '数据与建模'
               UNION ALL
               SELECT 'PROJECT_VIEWER', '评审观察员', '只读') r
WHERE t.tmpl_code = 'ECONOMIC';

-- 期末设计模板预置角色
INSERT INTO template_role (template_id, role_code, role_name, remark)
SELECT t.id, r.code, r.name, r.remark
FROM project_template t
         JOIN (SELECT 'PROJECT_LEAD' AS code, '组长' AS name, '分工与汇总' AS remark
               UNION ALL
               SELECT 'PROJECT_MEMBER', '组员', '模块实现'
               UNION ALL
               SELECT 'PROJECT_VIEWER', '指导教师', '只读与评语') r
WHERE t.tmpl_code = 'THESIS';

-- 说明：项目权限点与项目菜单在建项目时，由 service 层按所选模板复制成
-- project_permission / project_menu 的初始记录，再与 project_role 建立关联。
-- 这里只放模板角色骨架，避免模板表膨胀。
