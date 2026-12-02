package com.teamcollab.controller.taskmodule;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.service.taskmodule.TaskService;
import com.teamcollab.vo.TaskVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目级任务列表：任务看板按项目上下文加载，权限由项目角色合并后判定
@RestController
@RequestMapping("/api")
public class ProjectTaskController {

    private final TaskService taskService;

    public ProjectTaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // 项目任务列表，游标分页；不传 status 时返回全部列，前端按状态分列展示
    @RequirePerm("project:task:view")
    @GetMapping("/projects/{projectId}/tasks")
    public List<TaskVO> listProjectTasks(@PathVariable("projectId") Long projectId,
                                         @RequestParam(value = "status", required = false) String status,
                                         @RequestParam(value = "phaseId", required = false) Long phaseId,
                                         @RequestParam(value = "cursorId", required = false) Long cursorId,
                                         @RequestParam(value = "limit", required = false) Integer limit) {
        return taskService.listProjectTasks(projectId, status, phaseId, cursorId, limit);
    }
}
