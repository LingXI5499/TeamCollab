package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.TaskStatus;
import com.teamtask.mapper.DepartmentMapper;
import com.teamtask.mapper.PositionMapper;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.ProjectMemberMapper;
import com.teamtask.mapper.TaskMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.entity.Department;
import com.teamtask.pojo.entity.Position;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.ProjectMember;
import com.teamtask.pojo.entity.Task;
import com.teamtask.pojo.entity.TenantUser;
import com.teamtask.pojo.vo.MemberStatsVO;
import com.teamtask.pojo.vo.OverviewVO;
import com.teamtask.pojo.vo.ProjectStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final TaskMapper taskMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final TenantUserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final PositionMapper positionMapper;
    private final PermissionService permissionService;
    private final BillingService billingService;

    public OverviewVO overview() {
        OverviewVO vo = new OverviewVO();
        Long userId = UserContext.userId();
        List<Long> visibleProjects = visibleProjectIds();
        vo.setMemberCount(userMapper.selectCount(null));
        vo.setProjectCount((long) visibleProjects.size());
        vo.setTaskCount(visibleProjects.isEmpty() ? 0 : taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .in(Task::getProjectId, visibleProjects)));
        vo.setMyTaskCount(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)));
        vo.setMyDoneCount(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId).eq(Task::getStatus, TaskStatus.DONE)));
        vo.setMyOverdueCount(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId).eq(Task::getStatus, TaskStatus.OVERDUE)));
        vo.setTodayDueCount(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId).eq(Task::getDueDate, LocalDate.now())));
        vo.setSubscription(billingService.subscription());
        vo.setProjects(projectStats());
        vo.setMembers(memberStats());
        return vo;
    }

    public List<ProjectStatsVO> projectStats() {
        List<Long> visible = visibleProjectIds();
        if (visible.isEmpty()) {
            return List.of();
        }
        List<Project> projects = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                .in(Project::getId, visible).orderByDesc(Project::getId));
        return projects.stream().map(project -> {
            ProjectStatsVO vo = new ProjectStatsVO();
            vo.setProjectId(project.getId());
            vo.setProjectName(project.getName());
            vo.setStatus(project.getStatus().name());
            long total = count(project.getId(), null);
            long done = count(project.getId(), TaskStatus.DONE);
            long inProgress = count(project.getId(), TaskStatus.IN_PROGRESS);
            long overdue = count(project.getId(), TaskStatus.OVERDUE);
            long notStarted = count(project.getId(), TaskStatus.NOT_STARTED);
            vo.setTotal(total);
            vo.setDone(done);
            vo.setInProgress(inProgress);
            vo.setOverdue(overdue);
            vo.setNotStarted(notStarted);
            vo.setProgress(total == 0 ? 0 : (int) (done * 100 / total));
            return vo;
        }).toList();
    }

    public List<MemberStatsVO> memberStats() {
        List<TenantUser> users = userMapper.selectList(new LambdaQueryWrapper<TenantUser>()
                .orderByAsc(TenantUser::getId));
        Map<Long, String> depts = departmentMapper.selectList(null).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Long, String> positions = positionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Position::getId, Position::getName));
        List<ProjectMember> memberships = projectMemberMapper.selectList(null);
        Map<Long, Long> projectCounts = new HashMap<>();
        memberships.forEach(m -> projectCounts.merge(m.getUserId(), 1L, Long::sum));
        return users.stream().map(user -> {
            MemberStatsVO vo = new MemberStatsVO();
            vo.setUserId(user.getId());
            vo.setUserName(user.getNickname());
            vo.setDepartmentName(depts.get(user.getDepartmentId()));
            vo.setPositionName(positions.get(user.getPositionId()));
            vo.setTotal(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getAssigneeId, user.getId())));
            vo.setDone(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getAssigneeId, user.getId()).eq(Task::getStatus, TaskStatus.DONE)));
            vo.setInProgress(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getAssigneeId, user.getId()).eq(Task::getStatus, TaskStatus.IN_PROGRESS)));
            vo.setOverdue(taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .eq(Task::getAssigneeId, user.getId()).eq(Task::getStatus, TaskStatus.OVERDUE)));
            vo.setProjectCount(projectCounts.getOrDefault(user.getId(), 0L));
            return vo;
        }).toList();
    }

    private long count(Long projectId, TaskStatus status) {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId);
        if (status != null) {
            wrapper.eq(Task::getStatus, status);
        }
        return taskMapper.selectCount(wrapper);
    }

    private List<Long> visibleProjectIds() {
        if (permissionService.isTenantAdmin()) {
            return projectMapper.selectList(null).stream().map(Project::getId).toList();
        }
        return permissionService.myProjectIds();
    }
}
