package com.teamcollab.service.taskmodule.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.TaskDependencyCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.taskmodule.TaskDependencyMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.TaskDependencyEntity;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.service.taskmodule.TaskDependencyService;
import com.teamcollab.vo.GanttVO;
import com.teamcollab.vo.TaskDependencyVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 任务依赖服务：插入前做环检测，保证依赖图始终是 DAG
@Service
public class TaskDependencyServiceImpl implements TaskDependencyService {

    private final TaskMapper taskMapper;
    private final TaskDependencyMapper taskDependencyMapper;

    public TaskDependencyServiceImpl(TaskMapper taskMapper,
                                     TaskDependencyMapper taskDependencyMapper) {
        this.taskMapper = taskMapper;
        this.taskDependencyMapper = taskDependencyMapper;
    }

    @Override
    @Transactional
    public TaskDependencyVO add(Long taskId, TaskDependencyCreateDTO dto) {
        TaskEntity task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        Long dependsOnTaskId = dto.getDependsOnTaskId();
        if (taskId.equals(dependsOnTaskId)) {
            throw BusinessException.badRequest("任务不能依赖自身");
        }
        TaskEntity dependsOn = taskMapper.selectById(dependsOnTaskId);
        if (dependsOn == null) {
            throw BusinessException.notFound("前置任务不存在");
        }
        if (!task.getProjectId().equals(dependsOn.getProjectId())) {
            throw BusinessException.badRequest("依赖任务必须属于同一项目");
        }
        List<TaskDependencyEntity> edges = taskDependencyMapper.selectByProject(task.getProjectId());
        Map<Long, List<Long>> adjacency = new HashMap<>();
        for (TaskDependencyEntity edge : edges) {
            if (taskId.equals(edge.getTaskId()) && dependsOnTaskId.equals(edge.getDependsOnTaskId())) {
                throw BusinessException.conflict("该依赖已存在");
            }
            adjacency.computeIfAbsent(edge.getTaskId(), key -> new ArrayList<>()).add(edge.getDependsOnTaskId());
        }
        // 若前置任务已经（间接）依赖当前任务，再加这条边就会成环
        if (reachable(dependsOnTaskId, taskId, adjacency, new HashSet<>())) {
            throw BusinessException.conflict("存在循环依赖");
        }
        TaskDependencyEntity dependency = new TaskDependencyEntity();
        dependency.setTenantId(UserContext.tenantId());
        dependency.setProjectId(task.getProjectId());
        dependency.setTaskId(taskId);
        dependency.setDependsOnTaskId(dependsOnTaskId);
        dependency.setDependencyType(isBlank(dto.getDependencyType()) ? "FS" : dto.getDependencyType());
        dependency.setLagDays(dto.getLagDays() == null ? 0 : dto.getLagDays());
        dependency.setCreateTime(LocalDateTime.now());
        taskDependencyMapper.insert(dependency);
        return toVO(dependency);
    }

    @Override
    @Transactional
    public void remove(Long taskId, Long dependencyId) {
        TaskDependencyEntity dependency = taskDependencyMapper.selectById(dependencyId);
        if (dependency == null || !taskId.equals(dependency.getTaskId())) {
            throw BusinessException.notFound("依赖不存在");
        }
        taskDependencyMapper.deleteById(dependencyId);
    }

    @Override
    public List<TaskDependencyVO> listByTask(Long taskId) {
        List<TaskDependencyVO> result = new ArrayList<>();
        for (TaskDependencyEntity entity : taskDependencyMapper.selectByTaskId(taskId)) {
            result.add(toVO(entity));
        }
        return result;
    }

    @Override
    public GanttVO gantt(Long projectId) {
        List<GanttVO.GanttTaskVO> tasks = taskMapper.selectGanttTasks(projectId);
        List<TaskDependencyEntity> edges = taskDependencyMapper.selectByProject(projectId);

        Map<Long, GanttVO.GanttTaskVO> taskMap = new LinkedHashMap<>();
        for (GanttVO.GanttTaskVO task : tasks) {
            taskMap.put(task.getId(), task);
        }
        // 依赖边方向：dependsOnTaskId（前置）-> taskId（后置），用于计算关键路径
        Map<Long, List<Long>> children = new HashMap<>();
        List<TaskDependencyVO> dependencies = new ArrayList<>();
        for (TaskDependencyEntity edge : edges) {
            dependencies.add(toVO(edge));
            children.computeIfAbsent(edge.getDependsOnTaskId(), key -> new ArrayList<>()).add(edge.getTaskId());
        }

        GanttVO gantt = new GanttVO();
        gantt.setTasks(tasks);
        gantt.setDependencies(dependencies);
        gantt.setCriticalPath(computeCriticalPath(tasks, taskMap, children));
        return gantt;
    }

    // 按任务工期做最长路径，得到关键路径上的任务序列
    private List<Long> computeCriticalPath(List<GanttVO.GanttTaskVO> tasks,
                                           Map<Long, GanttVO.GanttTaskVO> taskMap,
                                           Map<Long, List<Long>> children) {
        Map<Long, Long> memo = new HashMap<>();
        Long bestStart = null;
        long bestWeight = -1L;
        for (GanttVO.GanttTaskVO task : tasks) {
            long weight = longestFrom(task.getId(), taskMap, children, memo);
            if (weight > bestWeight) {
                bestWeight = weight;
                bestStart = task.getId();
            }
        }
        List<Long> path = new ArrayList<>();
        Long current = bestStart;
        while (current != null) {
            path.add(current);
            Long next = null;
            long nextWeight = -1L;
            List<Long> nexts = children.get(current);
            if (nexts != null) {
                for (Long candidate : nexts) {
                    if (!taskMap.containsKey(candidate)) {
                        continue;
                    }
                    long weight = longestFrom(candidate, taskMap, children, memo);
                    if (weight > nextWeight) {
                        nextWeight = weight;
                        next = candidate;
                    }
                }
            }
            current = next;
        }
        return path;
    }

    private long longestFrom(Long taskId, Map<Long, GanttVO.GanttTaskVO> taskMap,
                             Map<Long, List<Long>> children, Map<Long, Long> memo) {
        Long cached = memo.get(taskId);
        if (cached != null) {
            return cached;
        }
        long bestChild = 0L;
        List<Long> nexts = children.get(taskId);
        if (nexts != null) {
            for (Long next : nexts) {
                if (!taskMap.containsKey(next)) {
                    continue;
                }
                bestChild = Math.max(bestChild, longestFrom(next, taskMap, children, memo));
            }
        }
        long total = durationOf(taskId, taskMap) + bestChild;
        memo.put(taskId, total);
        return total;
    }

    private long durationOf(Long taskId, Map<Long, GanttVO.GanttTaskVO> taskMap) {
        GanttVO.GanttTaskVO task = taskMap.get(taskId);
        if (task == null || task.getStartDate() == null || task.getEndDate() == null) {
            return 1L;
        }
        long days = ChronoUnit.DAYS.between(task.getStartDate(), task.getEndDate()) + 1L;
        return Math.max(days, 1L);
    }

    private boolean reachable(Long start, Long target, Map<Long, List<Long>> adjacency, Set<Long> visited) {
        if (start.equals(target)) {
            return true;
        }
        if (!visited.add(start)) {
            return false;
        }
        List<Long> nexts = adjacency.get(start);
        if (nexts == null) {
            return false;
        }
        for (Long next : nexts) {
            if (reachable(next, target, adjacency, visited)) {
                return true;
            }
        }
        return false;
    }

    private TaskDependencyVO toVO(TaskDependencyEntity entity) {
        TaskDependencyVO vo = new TaskDependencyVO();
        vo.setId(entity.getId());
        vo.setTaskId(entity.getTaskId());
        vo.setDependsOnTaskId(entity.getDependsOnTaskId());
        vo.setDependencyType(entity.getDependencyType());
        vo.setLagDays(entity.getLagDays());
        return vo;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
