package com.teamcollab.service.project.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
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
import com.teamcollab.mapper.tenant.TenantMemberMapper;
import com.teamcollab.pojo.entity.ProjectApplyEntity;
import com.teamcollab.pojo.entity.ProjectApplyMemberEntity;
import com.teamcollab.pojo.entity.ProjectEntity;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.ProjectMemberRoleEntity;
import com.teamcollab.pojo.entity.ProjectPhaseEntity;
import com.teamcollab.pojo.entity.ProjectRoleEntity;
import com.teamcollab.pojo.entity.ProjectTemplateEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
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
    // 项目只保留一条固定主线，不再从模板复制阶段
    private static final List<String> CORE_PHASES = List.of("需求与原型", "开发实现", "测试验收", "上线与复盘");

    private final ProjectMapper projectMapper;
    private final ProjectTemplateMapper projectTemplateMapper;
    private final ProjectApplyMapper projectApplyMapper;
    private final ProjectApplyMemberMapper projectApplyMemberMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectMemberRoleMapper projectMemberRoleMapper;
    private final ProjectRoleMapper projectRoleMapper;
    private final ProjectPhaseMapper projectPhaseMapper;
    private final TenantMemberMapper tenantMemberMapper;
    private final IdGenerator idGenerator;

    public ProjectServiceImpl(ProjectMapper projectMapper,
                              ProjectTemplateMapper projectTemplateMapper,
                              ProjectApplyMapper projectApplyMapper,
                              ProjectApplyMemberMapper projectApplyMemberMapper,
                              ProjectMemberMapper projectMemberMapper,
                              ProjectMemberRoleMapper projectMemberRoleMapper,
                              ProjectRoleMapper projectRoleMapper,
                              ProjectPhaseMapper projectPhaseMapper,
                              TenantMemberMapper tenantMemberMapper,
                              IdGenerator idGenerator) {
        this.projectMapper = projectMapper;
        this.projectTemplateMapper = projectTemplateMapper;
        this.projectApplyMapper = projectApplyMapper;
        this.projectApplyMemberMapper = projectApplyMemberMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.projectMemberRoleMapper = projectMemberRoleMapper;
        this.projectRoleMapper = projectRoleMapper;
        this.projectPhaseMapper = projectPhaseMapper;
        this.tenantMemberMapper = tenantMemberMapper;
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
        // MVP 数据范围：BOSS 看本租户全部项目，普通成员只看自己参与的项目
        Long memberScope = isTenantOwner() ? null : UserContext.tenantMemberId();
        return projectMapper.selectProjectPage(cursorId, keyword, status, memberScope, pageSize);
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
        // MVP 取消阶段与验收策略，统一由项目负责人兜底
        String verifierPolicy = "PROJECT_OWNER";
        Long tenantId = UserContext.tenantId();
        Long currentMemberId = UserContext.tenantMemberId();
        Long ownerMemberId = dto.getOwnerMemberId() == null ? currentMemberId : dto.getOwnerMemberId();

        ProjectEntity project = new ProjectEntity();
        project.setTenantId(tenantId);
        project.setProjectCode(nextProjectCode());
        project.setProjectName(dto.getProjectName());
        project.setGoal(dto.getGoal());
        project.setDescription(dto.getDescription());
        // 不再依赖项目模板，旧字段保留为空，历史数据仍可读
        project.setTemplateId(null);
        project.setTemplateVersion(0);
        project.setTemplateContentHash(null);
        project.setIndustry(dto.getIndustry());
        project.setOwnerMemberId(ownerMemberId);
        project.setStartDate(dto.getStartDate());
        project.setEndDate(dto.getEndDate());
        project.setRolePolicyVersion(1);
        project.setVerifierPolicy(verifierPolicy);
        project.setDefaultVerifierMemberId(null);
        project.setStatus("ACTIVE");
        project.setCustomized(0);
        projectMapper.insert(project);

        // MVP 不再生成项目阶段，任务直接挂在项目下
        // 只建“项目负责人 / 项目成员”两个内置角色
        Map<String, Long> roleIdByCode = createCoreRoles(tenantId, project.getId());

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

        // MVP 小团队：项目默认对全团队可见，所有在职成员自动成为项目成员，
        // BOSS 创建任务时才能直接派给任意成员，不需要再单独维护项目成员名单。
        Long memberRoleId = roleIdByCode.get("PROJECT_MEMBER");
        List<TenantMemberEntity> tenantMembers = tenantMemberMapper.selectList(
                new QueryWrapper<TenantMemberEntity>()
                        .eq("tenant_id", tenantId)
                        .eq("is_deleted", 0)
                        .eq("seat_status", "ACTIVE"));
        for (TenantMemberEntity tenantMember : tenantMembers) {
            if (tenantMember.getId().equals(ownerMemberId)) {
                continue;
            }
            ProjectMemberEntity projectMember = new ProjectMemberEntity();
            projectMember.setTenantId(tenantId);
            projectMember.setProjectId(project.getId());
            projectMember.setMemberId(tenantMember.getId());
            projectMember.setJoinStatus("ACTIVE");
            projectMember.setJoinedAt(LocalDateTime.now());
            projectMemberMapper.insert(projectMember);

            if (memberRoleId != null) {
                ProjectMemberRoleEntity memberRole = new ProjectMemberRoleEntity();
                memberRole.setId(idGenerator.nextId());
                memberRole.setTenantId(tenantId);
                memberRole.setProjectId(project.getId());
                memberRole.setMemberId(tenantMember.getId());
                memberRole.setRoleId(memberRoleId);
                projectMemberRoleMapper.insert(memberRole);
            }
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

    // 固定四阶段：所有项目同一套交付主线，需要调整时在项目内改阶段即可
    private void createCorePhases(Long tenantId, Long projectId) {
        int sortNo = 10;
        for (String phaseName : CORE_PHASES) {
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

    /**
     * 项目内只建两个角色：负责人和成员。
     * 权限直接写死，不再读角色模板，避免模板/自定义角色把权限口径搞散。
     */
    private Map<String, Long> createCoreRoles(Long tenantId, Long projectId) {
        Map<String, Long> roleIdByCode = new HashMap<>();
        Map<String, Long> menuIdByCode = new HashMap<>();
        int menuSort = 10;

        // 项目菜单：只保留概览、任务、计划、成员四个入口，阶段已砍掉
        String[][] menus = {
                {"project:overview", "项目概览", "project:view"},
                {"project:tasks", "任务看板", "project:task:view"},
                {"project:plans", "计划", "project:plan:view"},
                {"project:members", "项目成员", "project:member:view"}
        };
        for (String[] menu : menus) {
            Long menuId = idGenerator.nextId();
            projectRoleMapper.insertProjectMenu(menuId, tenantId, projectId, menu[0],
                    menu[1], routePathOf(projectId, menu[0]), menu[2], menuSort);
            menuIdByCode.put(menu[0], menuId);
            menuSort += 10;
        }

        ProjectRoleEntity lead = new ProjectRoleEntity();
        lead.setTenantId(tenantId);
        lead.setProjectId(projectId);
        lead.setRoleCode("PROJECT_LEAD");
        lead.setRoleName("项目负责人");
        lead.setRoleType("BUILTIN");
        lead.setDataScope("PROJECT");
        lead.setSourceRoleCode("PROJECT_LEAD");
        lead.setTemplateVersion(0);
        lead.setIsCustomized(0);
        lead.setStatus(1);
        lead.setRemark("项目负责人：建任务、派任务、看全部任务");
        projectRoleMapper.insert(lead);
        roleIdByCode.put(lead.getRoleCode(), lead.getId());

        String[] leadPerms = {
                "project:view", "project:edit",
                "project:member:view", "project:member:invite",
                "project:task:view", "project:task:create", "project:task:assign", "project:task:verify",
                "project:chat:view", "project:chat:send", "project:chat:manage",
                "project:plan:view", "project:plan:manage"
        };
        insertRolePermissions(tenantId, projectId, lead.getId(), leadPerms);
        insertRoleMenus(tenantId, projectId, lead.getId(), menuIdByCode, menus);

        ProjectRoleEntity member = new ProjectRoleEntity();
        member.setTenantId(tenantId);
        member.setProjectId(projectId);
        member.setRoleCode("PROJECT_MEMBER");
        member.setRoleName("项目成员");
        member.setRoleType("BUILTIN");
        member.setDataScope("SELF");
        member.setSourceRoleCode("PROJECT_MEMBER");
        member.setTemplateVersion(0);
        member.setIsCustomized(0);
        member.setStatus(1);
        member.setRemark("项目成员：查看自己的任务并更新完成状态");
        projectRoleMapper.insert(member);
        roleIdByCode.put(member.getRoleCode(), member.getId());

        String[] memberPerms = {
                "project:view", "project:member:view",
                "project:task:view",
                "project:chat:view", "project:chat:send",
                "project:plan:view", "project:plan:manage"
        };
        insertRolePermissions(tenantId, projectId, member.getId(), memberPerms);
        insertRoleMenus(tenantId, projectId, member.getId(), menuIdByCode, menus);

        return roleIdByCode;
    }

    private void insertRolePermissions(Long tenantId, Long projectId, Long roleId, String[] permCodes) {
        for (String permCode : permCodes) {
            projectRoleMapper.insertRolePermission(idGenerator.nextId(), tenantId, projectId, roleId, permCode);
        }
    }

    private void insertRoleMenus(Long tenantId, Long projectId, Long roleId,
                                 Map<String, Long> menuIdByCode, String[][] menus) {
        for (String[] menu : menus) {
            projectRoleMapper.insertRoleMenu(idGenerator.nextId(), tenantId, projectId,
                    roleId, menuIdByCode.get(menu[0]));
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

    // JWT 不带团队角色，回查成员表判断是否 BOSS；BOSS 不受项目成员范围限制
    private boolean isTenantOwner() {
        Long memberId = UserContext.tenantMemberId();
        if (memberId == null) {
            return false;
        }
        TenantMemberEntity member = tenantMemberMapper.selectById(memberId);
        if (member == null) {
            return false;
        }
        return "OWNER".equals(member.getTeamRole()) || "TENANT_OWNER".equals(member.getTeamRole());
    }
}
