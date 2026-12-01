package com.teamcollab.controller.taskmodule;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TaskAssignDTO;
import com.teamcollab.dto.TaskCreateDTO;
import com.teamcollab.dto.TaskReasonDTO;
import com.teamcollab.dto.TaskSubmitDTO;
import com.teamcollab.dto.TaskUpdateDTO;
import com.teamcollab.dto.TaskVerifyDTO;
import com.teamcollab.service.taskmodule.TaskService;
import com.teamcollab.vo.TaskDetailVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 任务接口，路径与 docs/api-design.md §4.3 对齐
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // 创建任务 + 完成条件
    @RequirePerm("project:task:create")
    @PostMapping
    public TaskDetailVO create(@Valid @RequestBody TaskCreateDTO dto) {
        return taskService.create(dto);
    }

    // 任务详情
    @RequirePerm("project:task:view")
    @GetMapping("/{id}")
    public TaskDetailVO detail(@PathVariable("id") Long id) {
        return taskService.detail(id);
    }

    // 修改任务内容
    @RequirePerm("project:task:create")
    @PutMapping("/{id}")
    public TaskDetailVO update(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskUpdateDTO dto) {
        return taskService.update(id, dto);
    }

    // 改派负责人
    @RequirePerm("project:task:assign")
    @PutMapping("/{id}/assignee")
    public TaskDetailVO assign(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskAssignDTO dto) {
        return taskService.assign(id, dto);
    }

    // 开始任务（TODO / REOPENED -> DOING）
    @RequirePerm("project:task:create")
    @PostMapping("/{id}/start")
    public TaskDetailVO start(@PathVariable("id") Long id) {
        return taskService.start(id);
    }

    // 提交待验收
    @RequirePerm("project:task:submit")
    @PostMapping("/{id}/submission")
    public TaskDetailVO submit(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskSubmitDTO dto) {
        return taskService.submit(id, dto);
    }

    // 验收通过
    @RequirePerm("project:task:verify")
    @PostMapping("/{id}/verification")
    public TaskDetailVO verify(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskVerifyDTO dto) {
        return taskService.verify(id, dto);
    }

    // 退回
    @RequirePerm("project:task:verify")
    @PostMapping("/{id}/rejection")
    public TaskDetailVO reject(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskReasonDTO dto) {
        return taskService.reject(id, dto);
    }

    // 重开，重置完成条件
    @RequirePerm("project:task:verify")
    @PostMapping("/{id}/reopening")
    public TaskDetailVO reopen(@PathVariable("id") Long id) {
        return taskService.reopen(id);
    }

    // 标记阻塞
    @RequirePerm("project:task:create")
    @PostMapping("/{id}/blockage")
    public TaskDetailVO block(@PathVariable("id") Long id,
                              @Valid @RequestBody TaskReasonDTO dto) {
        return taskService.block(id, dto);
    }

    // 解除阻塞
    @RequirePerm("project:task:create")
    @DeleteMapping("/{id}/blockage")
    public TaskDetailVO unblock(@PathVariable("id") Long id) {
        return taskService.unblock(id);
    }
}
