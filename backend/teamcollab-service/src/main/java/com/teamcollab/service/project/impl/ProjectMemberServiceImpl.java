package com.teamcollab.service.project.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.ProjectMemberRoleDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.project.ProjectMemberRoleMapper;
import com.teamcollab.mapper.project.ProjectRoleMapper;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.ProjectMemberRoleEntity;
import com.teamcollab.service.project.ProjectMemberService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.ProjectMemberVO;
import com.teamcollab.vo.ProjectRoleVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 项目成员与项目角色：一人可多角色，权限不跨项目叠加
@Service
public class ProjectMemberServiceImpl implements ProjectMemberService {

    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectMemberRoleMapper projectMemberRoleMapper;
    private final ProjectRoleMapper projectRoleMapper;
    private final IdGenerator idGenerator;

    public ProjectMemberServiceImpl(ProjectMemberMapper projectMemberMapper,
                                    ProjectMemberRoleMapper projectMemberRoleMapper,
                                    ProjectRoleMapper projectRoleMapper,
                                    IdGenerator idGenerator) {
        this.projectMemberMapper = projectMemberMapper;
        this.projectMemberRoleMapper = projectMemberRoleMapper;
        this.projectRoleMapper = projectRoleMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<ProjectMemberVO> listMembers(Long projectId) {
        List<ProjectMemberVO> members = projectMemberMapper.selectProjectMembers(projectId);
        if (members.isEmpty()) {
            return members;
        }
        // 一次查出项目内全部成员角色，再按 memberId 聚合，避免逐行查询
        List<Map<String, Object>> roleRows = projectMemberRoleMapper.selectMemberRoles(projectId);
        Map<Long, List<String>> rolesByMember = new HashMap<>();
        Map<Long, List<String>> roleNamesByMember = new HashMap<>();
        for (Map<String, Object> row : roleRows) {
            Long memberId = toLong(row.get("memberId"));
            if (memberId == null) {
                continue;
            }
            String roleCode = row.get("roleCode") == null ? null : String.valueOf(row.get("roleCode"));
            String roleName = row.get("roleName") == null ? null : String.valueOf(row.get("roleName"));
            if (roleCode != null) {
                rolesByMember.computeIfAbsent(memberId, key -> new ArrayList<>()).add(roleCode);
            }
            if (roleName != null) {
                roleNamesByMember.computeIfAbsent(memberId, key -> new ArrayList<>()).add(roleName);
            }
        }
        for (ProjectMemberVO member : members) {
            member.setRoles(rolesByMember.getOrDefault(member.getMemberId(), List.of()));
            member.setRoleNames(roleNamesByMember.getOrDefault(member.getMemberId(), List.of()));
        }
        return members;
    }

    @Override
    @Transactional
    public void assignRoles(Long projectId, Long memberId, ProjectMemberRoleDTO dto) {
        ProjectMemberEntity member = projectMemberMapper.selectMember(projectId, memberId);
        if (member == null) {
            throw BusinessException.badRequest("成员不在该项目中");
        }
        List<String> roles = dto.getRoles();
        if (roles == null || roles.isEmpty()) {
            throw BusinessException.badRequest("至少选择一个项目角色");
        }
        // 角色编码必须属于当前项目，不能借用其他项目的角色
        Map<String, Long> roleIdByCode = new HashMap<>();
        for (ProjectRoleVO projectRole : projectRoleMapper.selectRoleList(projectId)) {
            roleIdByCode.put(projectRole.getRoleCode(), projectRole.getId());
        }
        Set<String> distinctRoles = new LinkedHashSet<>(roles);
        for (String roleCode : distinctRoles) {
            if (!roleIdByCode.containsKey(roleCode)) {
                throw BusinessException.badRequest("项目角色不存在：" + roleCode);
            }
        }
        projectMemberRoleMapper.deleteByProjectAndMember(projectId, memberId);
        Long tenantId = UserContext.tenantId();
        for (String roleCode : distinctRoles) {
            ProjectMemberRoleEntity memberRole = new ProjectMemberRoleEntity();
            memberRole.setId(idGenerator.nextId());
            memberRole.setTenantId(tenantId);
            memberRole.setProjectId(projectId);
            memberRole.setMemberId(memberId);
            memberRole.setRoleId(roleIdByCode.get(roleCode));
            projectMemberRoleMapper.insert(memberRole);
        }
    }

    @Override
    public List<ProjectRoleVO> listRoles(Long projectId) {
        return projectRoleMapper.selectRoleList(projectId);
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        return Long.valueOf(String.valueOf(value));
    }
}
