package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 创建项目入参：模板初始化角色与阶段
@Data
public class ProjectCreateDTO {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 128, message = "项目名称不能超过 128 字")
    private String projectName;

    @NotBlank(message = "项目目标不能为空")
    @Size(min = 20, max = 500, message = "项目目标需 20–500 字")
    private String goal;

    private String description;

    @NotNull(message = "请选择项目模板")
    private Long templateId;

    private String industry;

    // 项目负责人，默认为当前成员
    private Long ownerMemberId;

    private java.time.LocalDate startDate;

    private java.time.LocalDate endDate;

    // PHASE_OWNER / PROJECT_OWNER / DESIGNATED
    private String verifierPolicy;

    // verifierPolicy=DESIGNATED 时必填
    private Long defaultVerifierMemberId;
}
