package com.teamcollab.controller.taskmodule;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TaskDelayApplyDTO;
import com.teamcollab.dto.TaskReasonDTO;
import com.teamcollab.service.taskmodule.TaskDelayService;
import com.teamcollab.vo.TaskDelayApplyVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 任务延期申请接口，路径与 docs/api-design.md 的延期子资源对齐
@RestController
@RequestMapping("/api/tasks/{taskId}/delay-applications")
public class TaskDelayController {

    private final TaskDelayService taskDelayService;

    public TaskDelayController(TaskDelayService taskDelayService) {
        this.taskDelayService = taskDelayService;
    }

    // 发起延期申请
    @RequirePerm("project:task:submit")
    @PostMapping
    public TaskDelayApplyVO apply(@PathVariable("taskId") Long taskId,
                                  @Valid @RequestBody TaskDelayApplyDTO dto) {
        return taskDelayService.apply(taskId, dto);
    }

    // 延期申请历史
    @RequirePerm("project:task:view")
    @GetMapping
    public List<TaskDelayApplyVO> list(@PathVariable("taskId") Long taskId) {
        return taskDelayService.list(taskId);
    }

    // 审批通过：回写任务截止日
    @RequirePerm("project:task:verify")
    @PostMapping("/{applyId}/approve")
    public void approve(@PathVariable("taskId") Long taskId,
                        @PathVariable("applyId") Long applyId) {
        taskDelayService.approve(applyId);
    }

    // 审批驳回
    @RequirePerm("project:task:verify")
    @PostMapping("/{applyId}/reject")
    public void reject(@PathVariable("taskId") Long taskId,
                       @PathVariable("applyId") Long applyId,
                       @Valid @RequestBody TaskReasonDTO dto) {
        taskDelayService.reject(applyId, dto.getReason());
    }
}
