package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.ChannelType;
import com.teamtask.common.enums.ProjectStatus;
import com.teamtask.common.enums.TaskStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ChatChannelMapper;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.mapper.DepartmentMapper;
import com.teamtask.mapper.PositionMapper;
import com.teamtask.mapper.ProjectFolderMapper;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.ProjectMemberMapper;
import com.teamtask.mapper.TaskMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.ProjectCreateRequest;
import com.teamtask.pojo.dto.ProjectMemberRequest;
import com.teamtask.pojo.dto.ProjectUpdateRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatChannelMember;
import com.teamtask.pojo.entity.Department;
import com.teamtask.pojo.entity.Position;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.ProjectFolder;
import com.teamtask.pojo.entity.ProjectMember;
import com.teamtask.pojo.entity.Task;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectFolderMapper folderMapper;
    private final TaskMapper taskMapper;
    private final TenantUserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final PositionMapper positionMapper;
    private final ChatChannelMapper chatChannelMapper;
    private final ChatChannelMemberMapper chatChannelMemberMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<Project> list(String keyword, String status) {
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Project::getName, keyword)
                    .or().like(Project::getCode, keyword)
                    .or().like(Project::getDescription, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Project::getStatus, ProjectStatus.valueOf(status));
        }
        if (!permissionService.isTenantAdmin()) {
            List<Long> ids = permissionService.myProjectIds();
            if (ids.isEmpty()) {
                return List.of();
            }
            wrapper.in(Project::getId, ids);
        }
        wrapper.orderByDesc(Project::getId);
        List<Project> projects = projectMapper.selectList(wrapper);
        fillProjects(projects);
        return projects;
    }

    public Map<String, Object> detail(Long id) {
        permissionService.requireProjectMember(id);
        Project project = projectMapper.selectById(id);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        fillProjects(List.of(project));
        List<ProjectMember> members = projectMemberMapper.selectList(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, id));
        fillMembers(members);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("project", project);
        map.put("members", members);
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public Project create(ProjectCreateRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Tenant tenant = tenantGuard.currentTenant();
        Long count = projectMapper.selectCount(null);
        if (tenant.getProjectLimit() != null && count >= tenant.getProjectLimit()) {
            throw new BusinessException(ResultCode.PROJECT_LIMIT);
        }
        Long ownerId = request.getOwnerId() == null ? UserContext.userId() : request.getOwnerId();
        validateUser(ownerId);

        Project project = new Project();
        project.setTenantId(TenantContext.requireTenantId());
        project.setName(request.getName());
        project.setCode(StringUtils.hasText(request.getCode()) ? request.getCode() : "P" + System.currentTimeMillis());
        project.setDescription(request.getDescription());
        project.setProjectType(request.getProjectType());
        project.setStatus(ProjectStatus.ACTIVE);
        project.setOwnerId(ownerId);
        project.setStartDate(request.getStartDate());
        project.setEndDate(request.getEndDate());
        projectMapper.insert(project);

        ChatChannel channel = new ChatChannel();
        channel.setTenantId(TenantContext.requireTenantId());
        channel.setProjectId(project.getId());
        channel.setType(ChannelType.PROJECT);
        channel.setName(project.getName() + "项目群");
        chatChannelMapper.insert(channel);

        ProjectFolder folder = new ProjectFolder();
        folder.setTenantId(TenantContext.requireTenantId());
        folder.setProjectId(project.getId());
        folder.setName("项目资料");
        folder.setCreatedBy(ownerId);
        folderMapper.insert(folder);

        project.setChatChannelId(channel.getId());
        project.setRootFolderId(folder.getId());
        projectMapper.updateById(project);

        List<Long> userIds = new ArrayList<>();
        userIds.add(ownerId);
        if (request.getMemberIds() != null) {
            userIds.addAll(request.getMemberIds());
        }
        for (Long userId : userIds.stream().distinct().toList()) {
            validateUser(userId);
            addProjectMember(project.getId(), userId, userId.equals(ownerId) ? "PM" : "DEV");
            addChannelMember(channel.getId(), userId);
        }
        return project;
    }

    public Project update(Long id, ProjectUpdateRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Project project = projectMapper.selectById(id);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (request.getName() != null) {
            project.setName(request.getName());
        }
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription());
        }
        if (request.getProjectType() != null) {
            project.setProjectType(request.getProjectType());
        }
        if (request.getStatus() != null) {
            project.setStatus(request.getStatus());
        }
        if (request.getOwnerId() != null) {
            validateUser(request.getOwnerId());
            project.setOwnerId(request.getOwnerId());
        }
        if (request.getStartDate() != null) {
            project.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            project.setEndDate(request.getEndDate());
        }
        projectMapper.updateById(project);
        return project;
    }

    public void archive(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Project project = projectMapper.selectById(id);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        project.setStatus(ProjectStatus.ARCHIVED);
        projectMapper.updateById(project);
    }

    public List<ProjectMember> members(Long projectId) {
        permissionService.requireProjectMember(projectId);
        List<ProjectMember> members = projectMemberMapper.selectList(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId));
        fillMembers(members);
        return members;
    }

    public ProjectMember addMember(Long projectId, ProjectMemberRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Project project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        validateUser(request.getUserId());
        Long exists = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, request.getUserId()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DUPLICATE, "成员已在项目中");
        }
        addProjectMember(projectId, request.getUserId(),
                StringUtils.hasText(request.getProjectRole()) ? request.getProjectRole() : "DEV");
        addChannelMember(project.getChatChannelId(), request.getUserId());
        return projectMemberMapper.selectOne(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, request.getUserId()));
    }

    public void removeMember(Long projectId, Long userId) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Project project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (userId.equals(project.getOwnerId())) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "不能移除项目负责人");
        }
        projectMemberMapper.delete(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, userId));
        if (project.getChatChannelId() != null) {
            chatChannelMemberMapper.delete(new LambdaQueryWrapper<ChatChannelMember>()
                    .eq(ChatChannelMember::getChannelId, project.getChatChannelId())
                    .eq(ChatChannelMember::getUserId, userId));
        }
    }

    private void addProjectMember(Long projectId, Long userId, String role) {
        ProjectMember member = new ProjectMember();
        member.setTenantId(TenantContext.requireTenantId());
        member.setProjectId(projectId);
        member.setUserId(userId);
        member.setProjectRole(role);
        projectMemberMapper.insert(member);
    }

    private void addChannelMember(Long channelId, Long userId) {
        if (channelId == null) {
            return;
        }
        Long exists = chatChannelMemberMapper.selectCount(new LambdaQueryWrapper<ChatChannelMember>()
                .eq(ChatChannelMember::getChannelId, channelId)
                .eq(ChatChannelMember::getUserId, userId));
        if (exists == null || exists == 0) {
            ChatChannelMember member = new ChatChannelMember();
            member.setTenantId(TenantContext.requireTenantId());
            member.setChannelId(channelId);
            member.setUserId(userId);
            member.setLastReadAt(LocalDateTime.now());
            chatChannelMemberMapper.insert(member);
        }
    }

    private void validateUser(Long userId) {
        TenantUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "成员不存在");
        }
    }

    private void fillProjects(List<Project> projects) {
        if (projects.isEmpty()) {
            return;
        }
        Map<Long, String> owners = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        for (Project project : projects) {
            project.setOwnerName(owners.get(project.getOwnerId()));
            project.setMemberCount(projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                    .eq(ProjectMember::getProjectId, project.getId())));
            project.setTaskTotal(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getProjectId, project.getId())));
            project.setTaskDone(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getProjectId, project.getId())
                    .eq(Task::getStatus, TaskStatus.DONE)));
        }
    }

    private void fillMembers(List<ProjectMember> members) {
        if (members.isEmpty()) {
            return;
        }
        Map<Long, TenantUser> users = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, Function.identity()));
        Map<Long, String> depts = departmentMapper.selectList(null).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Long, String> positions = positionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Position::getId, Position::getName));
        for (ProjectMember member : members) {
            TenantUser user = users.get(member.getUserId());
            if (user != null) {
                member.setUserName(user.getNickname());
                member.setDepartmentName(depts.get(user.getDepartmentId()));
                member.setPositionName(positions.get(user.getPositionId()));
            }
        }
    }
}
