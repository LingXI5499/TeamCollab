package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.TaskStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.NotificationMapper;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.ProjectMemberMapper;
import com.teamtask.mapper.TaskCollaboratorMapper;
import com.teamtask.mapper.TaskCommentMapper;
import com.teamtask.mapper.TaskLogMapper;
import com.teamtask.mapper.TaskMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.AssignRequest;
import com.teamtask.pojo.dto.CommentRequest;
import com.teamtask.pojo.dto.TaskActionRequest;
import com.teamtask.pojo.dto.TaskCreateRequest;
import com.teamtask.pojo.dto.TaskUpdateRequest;
import com.teamtask.pojo.entity.Notification;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.ProjectMember;
import com.teamtask.pojo.entity.Task;
import com.teamtask.pojo.entity.TaskCollaborator;
import com.teamtask.pojo.entity.TaskComment;
import com.teamtask.pojo.entity.TaskLog;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskMapper taskMapper;
    private final TaskCollaboratorMapper collaboratorMapper;
    private final TaskCommentMapper commentMapper;
    private final TaskLogMapper logMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final TenantUserMapper userMapper;
    private final NotificationMapper notificationMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public PageResult<Task> list(Long projectId, Long assigneeId, String status, String keyword, long page, long size) {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            permissionService.requireProjectMember(projectId);
            wrapper.eq(Task::getProjectId, projectId);
        } else if (!permissionService.isTenantAdmin()) {
            List<Long> projectIds = permissionService.myProjectIds();
            if (projectIds.isEmpty()) {
                return PageResult.empty();
            }
            wrapper.in(Task::getProjectId, projectIds);
        }
        if (assigneeId != null) {
            wrapper.eq(Task::getAssigneeId, assigneeId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Task::getStatus, TaskStatus.valueOf(status));
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Task::getTitle, keyword);
        }
        wrapper.orderByDesc(Task::getId);
        Page<Task> p = new Page<>(page, size);
        taskMapper.selectPage(p, wrapper);
        fillTasks(p.getRecords());
        return new PageResult<>(p.getTotal(), p.getRecords());
    }

    public PageResult<Task> my(String status, long page, long size) {
        Long userId = UserContext.userId();
        List<Long> collaborateIds = collaboratorMapper.selectList(new LambdaQueryWrapper<TaskCollaborator>()
                        .eq(TaskCollaborator::getUserId, userId))
                .stream().map(TaskCollaborator::getTaskId).toList();
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        if (collaborateIds.isEmpty()) {
            wrapper.eq(Task::getAssigneeId, userId);
        } else {
            wrapper.and(w -> w.eq(Task::getAssigneeId, userId).or().in(Task::getId, collaborateIds));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Task::getStatus, TaskStatus.valueOf(status));
        }
        wrapper.orderByDesc(Task::getId);
        Page<Task> p = new Page<>(page, size);
        taskMapper.selectPage(p, wrapper);
        fillTasks(p.getRecords());
        return new PageResult<>(p.getTotal(), p.getRecords());
    }

    public Task detail(Long id) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        fillTasks(List.of(task));
        List<TaskCollaborator> collaborators = collaboratorMapper.selectList(new LambdaQueryWrapper<TaskCollaborator>()
                .eq(TaskCollaborator::getTaskId, id));
        List<Long> userIds = collaborators.stream().map(TaskCollaborator::getUserId).toList();
        if (!userIds.isEmpty()) {
            task.setCollaborators(userMapper.selectBatchIds(userIds));
        } else {
            task.setCollaborators(List.of());
        }
        return task;
    }

    @Transactional(rollbackFor = Exception.class)
    public Task create(TaskCreateRequest request) {
        permissionService.requireProjectMember(request.getProjectId());
        tenantGuard.requireWritable();
        Long assigneeId = request.getAssigneeId();
        if (assigneeId != null) {
            validateProjectMember(request.getProjectId(), assigneeId);
        }
        Task task = new Task();
        task.setTenantId(TenantContext.requireTenantId());
        task.setProjectId(request.getProjectId());
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setPriority(StringUtils.hasText(request.getPriority()) ? request.getPriority() : "MEDIUM");
        task.setStatus(TaskStatus.NOT_STARTED);
        task.setAssigneeId(assigneeId);
        task.setCreatorId(UserContext.userId());
        task.setStartDate(request.getStartDate());
        task.setDueDate(request.getDueDate());
        task.setSort(0);
        taskMapper.insert(task);

        saveCollaborators(task.getId(), request.getCollaboratorIds());
        log(task.getId(), "CREATE", null, TaskStatus.NOT_STARTED.name(), "创建任务");
        notifyAssignee(task, "新任务指派", "你被指派了任务「" + task.getTitle() + "」。");
        return task;
    }

    public Task update(Long id, TaskUpdateRequest request) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        checkEditable(task);
        if (request.getTitle() != null) {
            task.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getAssigneeId() != null) {
            validateProjectMember(task.getProjectId(), request.getAssigneeId());
            task.setAssigneeId(request.getAssigneeId());
        }
        if (request.getStartDate() != null) {
            task.setStartDate(request.getStartDate());
        }
        if (request.getDueDate() != null) {
            task.setDueDate(request.getDueDate());
        }
        taskMapper.updateById(task);
        if (request.getCollaboratorIds() != null) {
            collaboratorMapper.delete(new LambdaQueryWrapper<TaskCollaborator>()
                    .eq(TaskCollaborator::getTaskId, id));
            saveCollaborators(id, request.getCollaboratorIds());
        }
        log(id, "UPDATE", null, null, "更新任务");
        notifyAssignee(task, "任务已更新", "任务「" + task.getTitle() + "」已更新。");
        return task;
    }

    public Task assign(Long id, AssignRequest request) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        validateProjectMember(task.getProjectId(), request.getAssigneeId());
        task.setAssigneeId(request.getAssigneeId());
        taskMapper.updateById(task);
        log(id, "ASSIGN", null, null, "指派给成员 " + request.getAssigneeId());
        notifyAssignee(task, "任务已指派给你", "任务「" + task.getTitle() + "」已指派给你。");
        return task;
    }

    public Task start(Long id, TaskActionRequest request) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        if (task.getStatus() != TaskStatus.NOT_STARTED && task.getStatus() != TaskStatus.OVERDUE) {
            throw new BusinessException(ResultCode.STATUS_INVALID);
        }
        String from = task.getStatus().name();
        task.setStatus(TaskStatus.IN_PROGRESS);
        taskMapper.updateById(task);
        log(id, "START", from, TaskStatus.IN_PROGRESS.name(),
                request == null ? null : request.getRemark());
        return task;
    }

    public Task complete(Long id, TaskActionRequest request) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        if (task.getStatus() != TaskStatus.IN_PROGRESS && task.getStatus() != TaskStatus.OVERDUE) {
            throw new BusinessException(ResultCode.STATUS_INVALID);
        }
        String from = task.getStatus().name();
        task.setStatus(TaskStatus.DONE);
        task.setCompletedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        log(id, "COMPLETE", from, TaskStatus.DONE.name(),
                request == null ? null : request.getRemark());
        if (task.getCreatorId() != null && !task.getCreatorId().equals(UserContext.userId())) {
            notify(task.getCreatorId(), "任务已完成", "任务「" + task.getTitle() + "」已完成。", id);
        }
        return task;
    }

    public Task archive(Long id, TaskActionRequest request) {
        Task task = requireTask(id);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        if (task.getStatus() != TaskStatus.DONE && task.getStatus() != TaskStatus.OVERDUE) {
            throw new BusinessException(ResultCode.STATUS_INVALID);
        }
        String from = task.getStatus().name();
        task.setStatus(TaskStatus.ARCHIVED);
        task.setArchivedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        log(id, "ARCHIVE", from, TaskStatus.ARCHIVED.name(),
                request == null ? null : request.getRemark());
        return task;
    }

    public List<TaskComment> comments(Long taskId) {
        Task task = requireTask(taskId);
        permissionService.requireProjectMember(task.getProjectId());
        List<TaskComment> comments = commentMapper.selectList(new LambdaQueryWrapper<TaskComment>()
                .eq(TaskComment::getTaskId, taskId)
                .orderByAsc(TaskComment::getId));
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        comments.forEach(c -> c.setUserName(names.get(c.getUserId())));
        return comments;
    }

    public TaskComment addComment(Long taskId, CommentRequest request) {
        Task task = requireTask(taskId);
        permissionService.requireProjectMember(task.getProjectId());
        tenantGuard.requireWritable();
        TaskComment comment = new TaskComment();
        comment.setTenantId(TenantContext.requireTenantId());
        comment.setTaskId(taskId);
        comment.setUserId(UserContext.userId());
        comment.setContent(request.getContent());
        commentMapper.insert(comment);
        comment.setUserName(UserContext.require().getNickname());
        return comment;
    }

    public List<TaskLog> logs(Long taskId) {
        Task task = requireTask(taskId);
        permissionService.requireProjectMember(task.getProjectId());
        List<TaskLog> logs = logMapper.selectList(new LambdaQueryWrapper<TaskLog>()
                .eq(TaskLog::getTaskId, taskId)
                .orderByAsc(TaskLog::getId));
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        logs.forEach(l -> l.setOperatorName(names.get(l.getOperatorId())));
        return logs;
    }

    private Task requireTask(Long id) {
        Task task = taskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        return task;
    }

    private void checkEditable(Task task) {
        if (permissionService.isTenantAdmin()) {
            return;
        }
        Long userId = UserContext.userId();
        if (userId.equals(task.getCreatorId()) || userId.equals(task.getAssigneeId())) {
            return;
        }
        Project project = projectMapper.selectById(task.getProjectId());
        if (project != null && userId.equals(project.getOwnerId())) {
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN);
    }

    private void validateProjectMember(Long projectId, Long userId) {
        Long count = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, userId));
        if (count == null || count == 0) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "负责人不是项目成员");
        }
    }

    private void saveCollaborators(Long taskId, List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        Task task = taskMapper.selectById(taskId);
        for (Long userId : userIds.stream().distinct().toList()) {
            validateProjectMember(task.getProjectId(), userId);
            TaskCollaborator collaborator = new TaskCollaborator();
            collaborator.setTenantId(TenantContext.requireTenantId());
            collaborator.setTaskId(taskId);
            collaborator.setUserId(userId);
            collaboratorMapper.insert(collaborator);
        }
    }

    private void fillTasks(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return;
        }
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        Map<Long, String> projects = projectMapper.selectList(null).stream()
                .collect(Collectors.toMap(Project::getId, Project::getName));
        tasks.forEach(task -> {
            task.setAssigneeName(names.get(task.getAssigneeId()));
            task.setCreatorName(names.get(task.getCreatorId()));
            task.setProjectName(projects.get(task.getProjectId()));
        });
    }

    private void log(Long taskId, String action, String from, String to, String remark) {
        TaskLog log = new TaskLog();
        log.setTenantId(TenantContext.requireTenantId());
        log.setTaskId(taskId);
        log.setAction(action);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorId(UserContext.userId());
        log.setRemark(remark);
        logMapper.insert(log);
    }

    private void notifyAssignee(Task task, String title, String content) {
        if (task.getAssigneeId() == null) {
            return;
        }
        notify(task.getAssigneeId(), title, content, task.getId());
    }

    private void notify(Long userId, String title, String content, Long taskId) {
        if (userId == null || userId.equals(UserContext.userId())) {
            return;
        }
        Notification notification = new Notification();
        notification.setTenantId(TenantContext.requireTenantId());
        notification.setUserId(userId);
        notification.setType("TASK");
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBizType("TASK");
        notification.setBizId(taskId);
        notification.setIsRead(false);
        notificationMapper.insert(notification);
    }
}
