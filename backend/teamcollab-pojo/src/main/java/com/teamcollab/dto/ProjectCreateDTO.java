package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// MVP 创建项目入参：只保留名称、目标、时间和负责人，阶段/模板/验收策略全部砍掉
@Data
public class ProjectCreateDTO {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 128, message = "项目名称不能超过 128 字")
    private String projectName;

    @Size(max = 500, message = "项目目标不能超过 500 字")
    private String goal;

    private String description;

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
