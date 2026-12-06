package com.teamcollab.controller.taskmodule;

import com.teamcollab.service.taskmodule.TaskService;
import com.teamcollab.vo.TaskVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 个人任务视图：主体恒为当前登录人，无需项目权限
@RestController
@RequestMapping("/api")
public class MyTaskController {

    private final TaskService taskService;

    public MyTaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // 我的任务（跨项目），支持状态与逾期过滤
    @GetMapping("/users/me/tasks")
    public List<TaskVO> listMyTasks(@RequestParam(value = "status", required = false) String status,
                                    @RequestParam(value = "overdue", required = false) Boolean overdue,
                                    @RequestParam(value = "cursorId", required = false) Long cursorId,
                                    @RequestParam(value = "limit", required = false) Integer limit) {
        return taskService.listMyTasks(status, overdue, cursorId, limit);
    }

    // 待我验收
    @GetMapping("/users/me/task-verifications")
    public List<TaskVO> listVerifierTasks(@RequestParam(value = "cursorId", required = false) Long cursorId,
                                          @RequestParam(value = "limit", required = false) Integer limit) {
        return taskService.listVerifierTasks(cursorId, limit);
    }
}
