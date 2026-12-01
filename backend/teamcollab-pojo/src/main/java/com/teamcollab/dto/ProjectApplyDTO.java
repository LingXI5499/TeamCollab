package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

// 项目申请入参：MEMBER 发起，OWNER/ADMIN 审批
@Data
public class ProjectApplyDTO {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 128, message = "项目名称不能超过 128 字")
    private String projectName;

    @NotBlank(message = "项目目标不能为空")
    @Size(min = 20, max = 500, message = "项目目标需 20–500 字")
    private String goal;

    private Long templateId;

    private String industry;

    // 预招募成员 tenant_member.id
    private List<Long> memberIds;
}
