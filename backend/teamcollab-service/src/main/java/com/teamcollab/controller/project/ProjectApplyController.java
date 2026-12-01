package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ProjectApplyDTO;
import com.teamcollab.service.project.ProjectService;
import com.teamcollab.vo.ProjectApplyVO;
import com.teamcollab.vo.ProjectVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目申请与审批接口，路径与 docs/api-design.md §4.2 对齐
@RestController
@RequestMapping("/api")
public class ProjectApplyController {

    private final ProjectService projectService;

    public ProjectApplyController(ProjectService projectService) {
        this.projectService = projectService;
    }

    // 成员发起项目申请
    @RequirePerm("team:project:apply")
    @PostMapping("/projects/apply")
    public ProjectApplyVO apply(@Valid @RequestBody ProjectApplyDTO dto) {
        return projectService.apply(dto);
    }

    // 申请单列表
    @RequirePerm("team:project:apply:approve")
    @GetMapping("/project-applications")
    public List<ProjectApplyVO> listApplies(@RequestParam(value = "status", required = false) String status) {
        return projectService.listApplies(status);
    }

    // 审批通过，服务端建项目
    @RequirePerm("team:project:apply:approve")
    @PostMapping("/project-applications/{id}/approve")
    public ProjectVO approveApply(@PathVariable("id") Long id) {
        return projectService.approveApply(id);
    }

    // 驳回申请，原因必填
    @RequirePerm("team:project:apply:approve")
    @PostMapping("/project-applications/{id}/reject")
    public void rejectApply(@PathVariable("id") Long id,
                            @Valid @RequestBody RejectRequest body) {
        projectService.rejectApply(id, body.getReason());
    }

    // 驳回入参只有原因一个字段，避免为它新建 DTO 文件
    public static class RejectRequest {

        @NotBlank(message = "驳回原因不能为空")
        private String reason;

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
}
