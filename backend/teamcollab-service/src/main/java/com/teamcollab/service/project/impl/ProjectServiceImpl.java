package com.teamcollab.service.project.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.ProjectApplyDTO;
import com.teamcollab.dto.ProjectCreateDTO;
import com.teamcollab.dto.ProjectUpdateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectApplyMapper;
import com.teamcollab.mapper.project.ProjectApplyMemberMapper;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.project.ProjectMemberRoleMapper;
import com.teamcollab.mapper.project.ProjectPhaseMapper;
import com.teamcollab.mapper.project.ProjectRoleMapper;
import com.teamcollab.mapper.project.ProjectTemplateMapper;
import com.teamcollab.mapper.project.ProjectTemplateRoleMapper;
import com.teamcollab.pojo.entity.ProjectApplyEntity;
import com.teamcollab.pojo.entity.ProjectApplyMemberEntity;
import com.teamcollab.pojo.entity.ProjectEntity;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.ProjectMemberRoleEntity;
import com.teamcollab.pojo.entity.ProjectPhaseEntity;
import com.teamcollab.pojo.entity.ProjectRoleEntity;
import com.teamcollab.pojo.entity.ProjectTemplateEntity;
import com.teamcollab.pojo.entity.ProjectTemplateRoleEntity;
import com.teamcollab.service.project.ProjectService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.ProjectApplyVO;
import com.teamcollab.vo.ProjectTemplateVO;
import com.teamcollab.vo.ProjectVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 项目：模板复制、创建初始化、申请审批
@Service
public class ProjectServiceImpl implements ProjectService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_VERIFIER_POLICY = "PHASE_OWNER";
    private static final String VERIFIER_POLICY_DESIGNATED = "DESIGNATED";

    private final ProjectMapper projectMapper;
    private final ProjectTemplateMapper projectTemplateMapper;
    private final ProjectTemplateRoleMapper projectTemplateRoleMapper;
    private final ProjectApplyMapper projectApplyMapper;
    private final ProjectApplyMemberMapper projectApplyMemberMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectMemberRoleMapper projectMemberRoleMapper;
    private final ProjectRoleMapper projectRoleMapper;
    private final ProjectPhaseMapper projectPhaseMapper;
    private final ObjectMapper objectMapper;
    private final IdGenerator idGenerator;

    public ProjectServiceImpl(ProjectMapper projectMapper,
                              ProjectTemplateMapper projectTemplateMapper,
                              ProjectTemplateRoleMapper projectTemplateRoleMapper,
                              ProjectApplyMapper projectApplyMapper,
                              ProjectApplyMemberMapper projectApplyMemberMapper,
                              ProjectMemberMapper projectMemberMapper,
                              ProjectMemberRoleMapper projectMemberRoleMapper,
                              ProjectRoleMapper projectRoleMapper,
                              ProjectPhaseMapper projectPhaseMapper,
                              ObjectMapper objectMapper,
                              IdGenerator idGenerator) {
        this.projectMapper = projectMapper;
        this.projectTemplateMapper = projectTemplateMapper;
        this.projectTemplateRoleMapper = projectTemplateRoleMapper;
        this.projectApplyMapper = projectApplyMapper;
        this.projectApplyMemberMapper = projectApplyMemberMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.projectMemberRoleMapper = projectMemberRoleMapper;
        this.projectRoleMapper = projectRoleMapper;
        this.projectPhaseMapper = projectPhaseMapper;
        this.objectMapper = objectMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<ProjectTemplateVO> listTemplates() {
        List<ProjectTemplateEntity> templates = projectTemplateMapper.selectAvailable();
        List<ProjectTemplateVO> result = new ArrayList<>(templates.size());
        for (ProjectTemplateEntity template : templates) {
            ProjectTemplateVO vo = new ProjectTemplateVO();
            vo.setId(template.getId());
            vo.setTmplCode(template.getTmplCode());
            vo.setTmplName(template.getTmplName());
            vo.setVersion(template.getVersion());
            vo.setContentJson(template.getContentJson());
            vo.setPlanScope(template.getPlanScope());
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<ProjectVO> listProjects(Long cursorId, String keyword, String status, Integer limit) {
        int pageSize = limit == null ? DEFAULT_PAGE_SIZE : limit;
        if (pageSize <= 0) {
            pageSize = DEFAULT_PAGE_SIZE;
        }
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }
        return projectMapper.selectProjectPage(cursorId, keyword, status, pageSize);
    }

    @Override
    public ProjectVO getProject(Long id) {
        ProjectVO project = projectMapper.selectProjectDetail(id);
        if (project == null) {
            throw BusinessException.forbidden("无权访问该项目");
        }
        return project;
    }

    @Override
    @Transactional
    public ProjectVO createProject(ProjectCreateDTO dto) {
        ProjectTemplateEntity template = projectTemplateMapper.selectById(dto.getTemplateId());
        if (template == null) {
            throw BusinessException.badRequest("项目模板不存在");
        }
        String verifierPolicy = isBlank(dto.getVerifierPolicy())
                ? DEFAULT_VERIFIER_POLICY : dto.getVerifierPolicy();
        assertVerifierPolicy(verifierPolicy, dto.getDefaultVerifierMemberId());
        Long tenantId = UserContext.tenantId();
        Long currentMemberId = UserContext.tenantMemberId();
        Long ownerMemberId = dto.getOwnerMemberId() == null ? currentMemberId : dto.getOwnerMemberId();

        ProjectEntity project = new ProjectEntity();
        project.setTenantId(tenantId);
        project.setProjectCode(nextProjectCode());
        project.setProjectName(dto.getProjectName());
        project.setGoal(dto.getGoal());
        project.setDescription(dto.getDescription());
        project.setTemplateId(template.getId());
        project.setTemplateVersion(template.getVersion());
        project.setTemplateContentHash(template.getContentHash());
        project.setIndustry(dto.getIndustry());
        project.setOwnerMemberId(ownerMemberId);
        project.setStartDate(dto.getStartDate());
        project.setEndDate(dto.getEndDate());
        project.setRolePolicyVersion(1);
        project.setVerifierPolicy(verifierPolicy);
        project.setDefaultVerifierMemberId(dto.getDefaultVerifierMemberId());
        project.setStatus("ACTIVE");
        project.setCustomized(0);
        projectMapper.insert(project);

        // 按模板蓝图初始化阶段，模板里只有阶段名称数组
        copyPhases(tenantId, project.getId(), template.getContentJson());
        // 按模板预置角色复制角色、权限、菜单
        Map<String, Long> roleIdByCode = copyRoles(tenantId, project.getId(), template);

        // 项目负责人自动入项目并授予 PROJECT_LEAD
        ProjectMemberEntity owner = new ProjectMemberEntity();
        owner.setTenantId(tenantId);
        owner.setProjectId(project.getId());
        owner.setMemberId(ownerMemberId);
        owner.setJoinStatus("ACTIVE");
        owner.setJoinedAt(LocalDateTime.now());
        projectMemberMapper.insert(owner);

        Long leadRoleId = roleIdByCode.get("PROJECT_LEAD");
        if (leadRoleId != null) {
            ProjectMemberRoleEntity memberRole = new ProjectMemberRoleEntity();
            memberRole.setId(idGenerator.nextId());
            memberRole.setTenantId(tenantId);
            memberRole.setProjectId(project.getId());
            memberRole.setMemberId(ownerMemberId);
            memberRole.setRoleId(leadRoleId);
            projectMemberRoleMapper.insert(memberRole);
        }
        return getProject(project.getId());
    }

    @Override
    @Transactional
    public ProjectVO updateProject(Long id, ProjectUpdateDTO dto) {
        ProjectEntity project = requireActiveProject(id);
        String verifierPolicy = isBlank(dto.getVerifierPolicy())
                ? DEFAULT_VERIFIER_POLICY : dto.getVerifierPolicy();
        assertVerifierPolicy(verifierPolicy, dto.getDefaultVerifierMemberId());
        if (dto.getOwnerMemberId() != null) {
            // 负责人必须仍是项目在册成员，否则任务派不出去
            ProjectMemberEntity owner = projectMemberMapper.selectMember(id, dto.getOwnerMemberId());
            if (owner == null) {
                throw BusinessException.badRequest("项目负责人必须是项目成员");
            }
            project.setOwnerMemberId(dto.getOwnerMemberId());
        }
        project.setProjectName(dto.getProjectName());
        project.setGoal(dto.getGoal());
        project.setDescription(dto.getDescription());
        project.setIndustry(dto.getIndustry());
        project.setStartDate(dto.getStartDate());
        project.setEndDate(dto.getEndDate());
        project.setVerifierPolicy(verifierPolicy);
        project.setDefaultVerifierMemberId(dto.getDefaultVerifierMemberId());
        projectMapper.updateById(project);
        return getProject(id);
    }

    @Override
    @Transactional
    public void archiveProject(Long id) {
        ProjectEntity project = projectMapper.selectById(id);
        if (project == null) {
            throw BusinessException.notFound("项目不存在");
        }
        project.setStatus("ARCHIVED");
        projectMapper.updateById(project);
    }

    @Override
    @Transactional
    public ProjectApplyVO apply(ProjectApplyDTO dto) {
        Long tenantId = UserContext.tenantId();
        Long applicantId = UserContext.tenantMemberId();
        ProjectApplyEntity apply = new ProjectApplyEntity();
        apply.setTenantId(tenantId);
        apply.setApplyNo(nextApplyNo());
        apply.setProjectName(dto.getProjectName());
        apply.setGoal(dto.getGoal());
        apply.setTemplateId(dto.getTemplateId());
        apply.setMemberCount(dto.getMemberIds() == null ? 0 : dto.getMemberIds().size());
        apply.setApplicantId(applicantId);
        apply.setStatus("PENDING");
        apply.setApplyTime(LocalDateTime.now());
        projectApplyMapper.insert(apply);

        if (dto.getMemberIds() != null && !dto.getMemberIds().isEmpty()) {
            Set<Long> memberIds = new LinkedHashSet<>(dto.getMemberIds());
            for (Long memberId : memberIds) {
                if (memberId == null) {
                    continue;
                }
                ProjectApplyMemberEntity applyMember = new ProjectApplyMemberEntity();
                applyMember.setTenantId(tenantId);
                applyMember.setApplyId(apply.getId());
                applyMember.setMemberId(memberId);
                projectApplyMemberMapper.insert(applyMember);
            }
        }
        return toApplyVO(apply);
    }

    @Override
    public List<ProjectApplyVO> listApplies(String status) {
        return projectApplyMapper.selectApplyList(status);
    }

    @Override
    @Transactional
    public ProjectVO approveApply(Long id) {
        ProjectApplyEntity apply = projectApplyMapper.selectById(id);
        if (apply == null) {
            throw BusinessException.notFound("项目申请不存在");
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw BusinessException.conflict("该申请已处理，不能重复审批");
        }
        ProjectCreateDTO dto = new ProjectCreateDTO();
        dto.setProjectName(apply.getProjectName());
        dto.setGoal(apply.getGoal());
        dto.setTemplateId(apply.getTemplateId() == null ? defaultTemplateId() : apply.getTemplateId());
        // 审批通过时申请人成为项目负责人，符合"申请人自动成为负责人"的约定
        dto.setOwnerMemberId(apply.getApplicantId());
        ProjectVO project = createProject(dto);

        apply.setStatus("APPROVED");
        apply.setApproverId(UserContext.tenantMemberId());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProjectId(project.getId());
        projectApplyMapper.updateById(apply);
        return project;
    }

    @Override
    @Transactional
    public void rejectApply(Long id, String reason) {
        ProjectApplyEntity apply = projectApplyMapper.selectById(id);
        if (apply == null) {
            throw BusinessException.notFound("项目申请不存在");
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw BusinessException.conflict("该申请已处理，不能重复驳回");
        }
        apply.setStatus("REJECTED");
        apply.setApproverId(UserContext.tenantMemberId());
        apply.setApproveTime(LocalDateTime.now());
        apply.setRejectReason(reason);
        projectApplyMapper.updateById(apply);
    }

    // 校验验收人策略与指定验收人是否配套
    private void assertVerifierPolicy(String verifierPolicy, Long defaultVerifierMemberId) {
        if (VERIFIER_POLICY_DESIGNATED.equals(verifierPolicy) && defaultVerifierMemberId == null) {
            throw BusinessException.badRequest("指定验收人时必须选择默认验收人");
        }
    }

    private ProjectEntity requireActiveProject(Long id) {
        ProjectEntity project = projectMapper.selectById(id);
        if (project == null) {
            throw BusinessException.notFound("项目不存在");
        }
        if (!"ACTIVE".equals(project.getStatus())) {
            throw BusinessException.conflict("项目已归档，不能修改");
        }
        return project;
    }

    // 模板 content_json 形如 {"phases":["需求与原型","开发实现"]}
    private void copyPhases(Long tenantId, Long projectId, String contentJson) {
        List<String> phaseNames = readStringArrayFromObject(contentJson, "phases");
        int sortNo = 10;
        for (String phaseName : phaseNames) {
            ProjectPhaseEntity phase = new ProjectPhaseEntity();
            phase.setTenantId(tenantId);
            phase.setProjectId(projectId);
            phase.setPhaseName(phaseName);
            phase.setSortNo(sortNo);
            phase.setStatus("PENDING");
            phase.setAcceptStatus("NONE");
            projectPhaseMapper.insert(phase);
            sortNo += 10;
        }
    }

    // 复制模板角色，并把角色模板里的权限/菜单落到项目内副本
    private Map<String, Long> copyRoles(Long tenantId, Long projectId, ProjectTemplateEntity template) {
        List<ProjectTemplateRoleEntity> templateRoles =
                projectTemplateRoleMapper.selectByTemplateId(template.getId());
        Map<String, Long> roleIdByCode = new HashMap<>();
        Map<String, Long> menuIdByCode = new HashMap<>();
        int menuSort = 10;
        for (ProjectTemplateRoleEntity templateRole : templateRoles) {
            ProjectRoleEntity role = new ProjectRoleEntity();
            role.setTenantId(tenantId);
            role.setProjectId(projectId);
            role.setRoleCode(templateRole.getRoleCode());
            role.setRoleName(templateRole.getRoleName());
            role.setRoleType("BUILTIN");
            role.setDataScope("PROJECT");
            role.setSourceRoleCode(templateRole.getRoleCode());
            role.setTemplateVersion(template.getVersion());
            role.setIsCustomized(0);
            role.setStatus(1);
            role.setRemark(templateRole.getRemark());
            projectRoleMapper.insert(role);
            roleIdByCode.put(role.getRoleCode(), role.getId());

            Set<String> permCodes = new LinkedHashSet<>(readFlatStringArray(
                    projectRoleMapper.selectTemplatePermissionsJson(templateRole.getRoleCode())));
            for (String permCode : permCodes) {
                projectRoleMapper.insertRolePermission(idGenerator.nextId(), tenantId, projectId,
                        role.getId(), permCode);
            }

            Set<String> menuCodes = new LinkedHashSet<>(readFlatStringArray(
                    projectRoleMapper.selectTemplateMenusJson(templateRole.getRoleCode())));
            for (String menuCode : menuCodes) {
                // 多个角色共享同一菜单，同一项目内只建一次，避免唯一键冲突
                Long menuId = menuIdByCode.get(menuCode);
                if (menuId == null) {
                    menuId = idGenerator.nextId();
                    projectRoleMapper.insertProjectMenu(menuId, tenantId, projectId, menuCode,
                            menuNameOf(menuCode), routePathOf(projectId, menuCode),
                            menuPermOf(menuCode), menuSort);
                    menuIdByCode.put(menuCode, menuId);
                    menuSort += 10;
                }
                projectRoleMapper.insertRoleMenu(idGenerator.nextId(), tenantId, projectId,
                        role.getId(), menuId);
            }
        }
        return roleIdByCode;
    }

    private List<String> readStringArrayFromObject(String contentJson, String fieldName) {
        if (isBlank(contentJson)) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(contentJson);
            JsonNode array = root.get(fieldName);
            return toTextList(array);
        } catch (Exception e) {
            throw BusinessException.badRequest("模板阶段配置解析失败");
        }
    }

    private List<String> readFlatStringArray(String json) {
        if (isBlank(json)) {
            return List.of();
        }
        try {
            return toTextList(objectMapper.readTree(json));
        } catch (Exception e) {
            throw BusinessException.badRequest("角色模板权限配置解析失败");
        }
    }

    private List<String> toTextList(JsonNode array) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : array) {
            if (item.isTextual() && !item.asText().isBlank()) {
                values.add(item.asText());
            }
        }
        return values;
    }

    // 菜单码转中文名称与前端路由，未知编码用编码本身兜底
    private String menuNameOf(String menuCode) {
        switch (menuCode) {
            case "project:overview":
                return "项目概览";
            case "project:phases":
                return "项目阶段";
            case "project:tasks":
                return "任务看板";
            case "project:plans":
                return "计划";
            case "project:members":
                return "项目成员";
            case "project:roles":
                return "项目角色";
            default:
                return menuCode;
        }
    }

    private String routePathOf(Long projectId, String menuCode) {
        String suffix = menuCode;
        int index = menuCode.lastIndexOf(':');
        if (index >= 0 && index < menuCode.length() - 1) {
            suffix = menuCode.substring(index + 1);
        }
        return "/projects/" + projectId + "/" + suffix;
    }

    private String menuPermOf(String menuCode) {
        switch (menuCode) {
            case "project:plans":
                return "project:plan:view";
            case "project:members":
                return "project:member:view";
            case "project:roles":
                return "project:role:view";
            default:
                return "project:view";
        }
    }

    private ProjectApplyVO toApplyVO(ProjectApplyEntity apply) {
        ProjectApplyVO vo = new ProjectApplyVO();
        vo.setId(apply.getId());
        vo.setApplyNo(apply.getApplyNo());
        vo.setProjectName(apply.getProjectName());
        vo.setGoal(apply.getGoal());
        vo.setTemplateId(apply.getTemplateId());
        vo.setMemberCount(apply.getMemberCount());
        vo.setApplicantId(apply.getApplicantId());
        vo.setApplicantName(UserContext.require().getUserName());
        vo.setStatus(apply.getStatus());
        vo.setRejectReason(apply.getRejectReason());
        vo.setProjectId(apply.getProjectId());
        vo.setApplyTime(apply.getApplyTime());
        return vo;
    }

    // 申请未选模板时回退到「自定义」空模板
    private Long defaultTemplateId() {
        List<ProjectTemplateEntity> templates = projectTemplateMapper.selectAvailable();
        for (ProjectTemplateEntity template : templates) {
            if ("CUSTOM".equals(template.getTmplCode())) {
                return template.getId();
            }
        }
        if (templates.isEmpty()) {
            throw BusinessException.badRequest("暂无可用项目模板");
        }
        return templates.get(0).getId();
    }

    private String nextProjectCode() {
        int year = LocalDate.now().getYear();
        long sequence = idGenerator.nextId() % 1000L;
        return "PRJ-" + year + "-" + String.format("%03d", sequence);
    }

    private String nextApplyNo() {
        return "PRA-" + LocalDate.now().getYear() + "-" + idGenerator.nextId();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
