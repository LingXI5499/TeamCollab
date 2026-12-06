package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.LoginUser;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ProjectMemberMapper;
import com.teamtask.pojo.entity.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PermissionService {

    private final ProjectMemberMapper projectMemberMapper;

    public LoginUser user() {
        return UserContext.require();
    }

    public Long tenantId() {
        return TenantContext.requireTenantId();
    }

    public boolean isTenantAdmin() {
        MemberRole role = user().getRole();
        return role == MemberRole.OWNER || role == MemberRole.ADMIN;
    }

    public void requireTenantAdmin() {
        if (!isTenantAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    public boolean isProjectMember(Long projectId) {
        Long userId = user().getUserId();
        Long count = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, userId));
        return count != null && count > 0;
    }

    public void requireProjectMember(Long projectId) {
        if (!isTenantAdmin() && !isProjectMember(projectId)) {
            throw new BusinessException(ResultCode.NOT_MEMBER);
        }
    }

    public List<Long> myProjectIds() {
        return projectMemberMapper.selectList(new LambdaQueryWrapper<ProjectMember>()
                        .eq(ProjectMember::getUserId, user().getUserId()))
                .stream().map(ProjectMember::getProjectId).toList();
    }
}
