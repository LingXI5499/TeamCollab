package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.enums.TaskStatus;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.TaskMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.Task;
import com.teamtask.pojo.entity.TenantUser;
import com.teamtask.pojo.vo.KanbanVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KanbanService {

    private final TaskMapper taskMapper;
    private final TenantUserMapper userMapper;
    private final ProjectMapper projectMapper;
    private final PermissionService permissionService;

    private static final Map<TaskStatus, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put(TaskStatus.NOT_STARTED, "未开始");
        LABELS.put(TaskStatus.IN_PROGRESS, "进行中");
        LABELS.put(TaskStatus.OVERDUE, "逾期");
        LABELS.put(TaskStatus.DONE, "结束");
        LABELS.put(TaskStatus.ARCHIVED, "归档");
    }

    public KanbanVO view(String scope, Long projectId, Long assigneeId, LocalDate date) {
        String normalized = scope == null ? "WEEK" : scope.toUpperCase(Locale.ROOT);
        LocalDate base = date == null ? LocalDate.now() : date;
        LocalDate start;
        LocalDate end;
        switch (normalized) {
            case "DAY" -> {
                start = base;
                end = base;
            }
            case "MONTH" -> {
                start = base.withDayOfMonth(1);
                end = base.withDayOfMonth(base.lengthOfMonth());
            }
            case "QUARTER" -> {
                int month = ((base.getMonthValue() - 1) / 3) * 3 + 1;
                start = LocalDate.of(base.getYear(), month, 1);
                end = start.plusMonths(3).minusDays(1);
            }
            case "YEAR" -> {
                start = LocalDate.of(base.getYear(), 1, 1);
                end = LocalDate.of(base.getYear(), 12, 31);
            }
            default -> {
                normalized = "WEEK";
                start = base.with(DayOfWeek.MONDAY);
                end = start.plusDays(6);
            }
        }

        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(Task::getDueDate, start).le(Task::getDueDate, end);
        if (projectId != null) {
            permissionService.requireProjectMember(projectId);
            wrapper.eq(Task::getProjectId, projectId);
        } else if (!permissionService.isTenantAdmin()) {
            List<Long> projectIds = permissionService.myProjectIds();
            if (projectIds.isEmpty()) {
                return empty(normalized, start, end);
            }
            wrapper.in(Task::getProjectId, projectIds);
        }
        if (assigneeId != null) {
            wrapper.eq(Task::getAssigneeId, assigneeId);
        }
        wrapper.orderByAsc(Task::getDueDate).orderByAsc(Task::getId);
        List<Task> tasks = taskMapper.selectList(wrapper);
        fillTasks(tasks);

        Map<TaskStatus, List<Task>> grouped = tasks.stream()
                .collect(Collectors.groupingBy(Task::getStatus));
        List<KanbanVO.Column> columns = new ArrayList<>();
        for (Map.Entry<TaskStatus, String> entry : LABELS.entrySet()) {
            List<Task> items = grouped.getOrDefault(entry.getKey(), List.of());
            KanbanVO.Column column = new KanbanVO.Column();
            column.setStatus(entry.getKey().name());
            column.setLabel(entry.getValue());
            column.setCount(items.size());
            column.setTasks(items);
            columns.add(column);
        }
        KanbanVO vo = new KanbanVO();
        vo.setScope(normalized);
        vo.setStartDate(start);
        vo.setEndDate(end);
        vo.setTotal(tasks.size());
        vo.setDone(tasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count());
        vo.setOverdue(tasks.stream().filter(t -> t.getStatus() == TaskStatus.OVERDUE).count());
        vo.setColumns(columns);
        return vo;
    }

    public KanbanVO my(String scope, LocalDate date) {
        return view(scope, null, com.teamtask.common.context.UserContext.userId(), date);
    }

    private KanbanVO empty(String scope, LocalDate start, LocalDate end) {
        KanbanVO vo = new KanbanVO();
        vo.setScope(scope);
        vo.setStartDate(start);
        vo.setEndDate(end);
        vo.setTotal(0);
        vo.setDone(0);
        vo.setOverdue(0);
        List<KanbanVO.Column> columns = new ArrayList<>();
        LABELS.forEach((status, label) -> {
            KanbanVO.Column column = new KanbanVO.Column();
            column.setStatus(status.name());
            column.setLabel(label);
            column.setCount(0);
            column.setTasks(List.of());
            columns.add(column);
        });
        vo.setColumns(columns);
        return vo;
    }

    private void fillTasks(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return;
        }
        Map<Long, String> users = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        Map<Long, String> projects = projectMapper.selectList(null).stream()
                .collect(Collectors.toMap(Project::getId, Project::getName, (a, b) -> a));
        tasks.forEach(task -> {
            task.setAssigneeName(users.get(task.getAssigneeId()));
            task.setProjectName(projects.get(task.getProjectId()));
        });
    }
}
