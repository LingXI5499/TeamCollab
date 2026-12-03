package com.teamcollab.controller.taskmodule;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TaskAssignDTO;
import com.teamcollab.dto.TaskCreateDTO;
import com.teamcollab.dto.TaskReasonDTO;
import com.teamcollab.dto.TaskStatusDTO;
import com.teamcollab.dto.TaskSubmitDTO;
import com.teamcollab.dto.TaskUpdateDTO;
import com.teamcollab.dto.TaskVerifyDTO;
import com.teamcollab.service.taskmodule.TaskService;
import com.teamcollab.vo.TaskBoardVO;
import com.teamcollab.vo.TaskDetailVO;
import com.teamcollab.vo.TaskVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 任务接口，路径与 docs/api-design.md §4.3 对齐
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // 创建任务：MVP 由 BOSS 创建并分配，服务层做身份校验
    @PostMapping
    public TaskDetailVO create(@Valid @RequestBody TaskCreateDTO dto) {
        return taskService.create(dto);
    }

    // 任务看板：BOSS 看全租户，成员只看自己的
    @GetMapping("/board")
    public TaskBoardVO board() {
        return taskService.board();
    }

    // BOSS 全租户任务列表：跨项目、跨成员
    @GetMapping
    public List<TaskVO> listAll(
            @RequestParam(value = "limit", required = false) Integer limit) {
        return taskService.listAllTasks(limit);
    }

    // 任务详情：普通成员只能看自己的
    @GetMapping("/{id}")
    public TaskDetailVO detail(@PathVariable("id") Long id) {
        return taskService.detail(id);
    }

    // 修改任务内容：BOSS
    @PutMapping("/{id}")
    public TaskDetailVO update(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskUpdateDTO dto) {
        return taskService.update(id, dto);
    }

    // 成员修改完成状态：只能改自己的任务，状态限 TODO/DOING/DONE
    @PutMapping("/{id}/status")
    public TaskDetailVO updateStatus(@PathVariable("id") Long id,
                                     @Valid @RequestBody TaskStatusDTO dto) {
        return taskService.updateStatus(id, dto);
    }

    // BOSS 删除任务
    @DeleteMapping("/{id}")
    public void delete(@PathVariable("id") Long id) {
        taskService.delete(id);
    }

    // 改派负责人：BOSS
    @PutMapping("/{id}/assignee")
    public TaskDetailVO assign(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskAssignDTO dto) {
        return taskService.assign(id, dto);
    }

    // 开始任务（TODO / REOPENED -> DOING）
    @PostMapping("/{id}/start")
    public TaskDetailVO start(@PathVariable("id") Long id) {
        return taskService.start(id);
    }

    // 提交待验收
    @PostMapping("/{id}/submission")
    public TaskDetailVO submit(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskSubmitDTO dto) {
        return taskService.submit(id, dto);
    }

    // 验收通过
    @PostMapping("/{id}/verification")
    public TaskDetailVO verify(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskVerifyDTO dto) {
        return taskService.verify(id, dto);
    }

    // 退回
    @PostMapping("/{id}/rejection")
    public TaskDetailVO reject(@PathVariable("id") Long id,
                               @Valid @RequestBody TaskReasonDTO dto) {
        return taskService.reject(id, dto);
    }

    // 重开，重置完成条件
    @PostMapping("/{id}/reopening")
    public TaskDetailVO reopen(@PathVariable("id") Long id) {
        return taskService.reopen(id);
    }

    // 标记阻塞
    @PostMapping("/{id}/blockage")
    public TaskDetailVO block(@PathVariable("id") Long id,
                              @Valid @RequestBody TaskReasonDTO dto) {
        return taskService.block(id, dto);
    }

    // 解除阻塞
    @DeleteMapping("/{id}/blockage")
    public TaskDetailVO unblock(@PathVariable("id") Long id) {
        return taskService.unblock(id);
    }
}
