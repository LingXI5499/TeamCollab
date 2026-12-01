package com.teamcollab.controller.taskmodule;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TaskDependencyCreateDTO;
import com.teamcollab.service.taskmodule.TaskDependencyService;
import com.teamcollab.vo.GanttVO;
import com.teamcollab.vo.TaskDependencyVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 任务依赖与项目甘特接口，路径与 docs/api-design.md §4.3 对齐
@RestController
@RequestMapping("/api")
public class TaskDependencyController {

    private final TaskDependencyService taskDependencyService;

    public TaskDependencyController(TaskDependencyService taskDependencyService) {
        this.taskDependencyService = taskDependencyService;
    }

    // 添加前置任务
    @RequirePerm("project:task:assign")
    @PostMapping("/tasks/{id}/dependencies")
    public TaskDependencyVO add(@PathVariable("id") Long id,
                                @Valid @RequestBody TaskDependencyCreateDTO dto) {
        return taskDependencyService.add(id, dto);
    }

    // 移除依赖
    @RequirePerm("project:task:assign")
    @DeleteMapping("/tasks/{id}/dependencies/{depId}")
    public void remove(@PathVariable("id") Long id,
                       @PathVariable("depId") Long depId) {
        taskDependencyService.remove(id, depId);
    }

    // 任务依赖列表
    @RequirePerm("project:task:view")
    @GetMapping("/tasks/{id}/dependencies")
    public List<TaskDependencyVO> listByTask(@PathVariable("id") Long id) {
        return taskDependencyService.listByTask(id);
    }

    // 项目甘特数据
    @RequirePerm("project:task:view")
    @GetMapping("/projects/{projectId}/gantt")
    public GanttVO gantt(@PathVariable("projectId") Long projectId) {
        return taskDependencyService.gantt(projectId);
    }
}
