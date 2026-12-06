package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 修改项目入参
@Data
public class ProjectUpdateDTO {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 128, message = "项目名称不能超过 128 字")
    private String projectName;

    @NotBlank(message = "项目目标不能为空")
    @Size(min = 20, max = 500, message = "项目目标需 20–500 字")
    private String goal;

    private String description;

    private String industry;

    private Long ownerMemberId;

    private java.time.LocalDate startDate;

    private java.time.LocalDate endDate;

    private String verifierPolicy;

    private Long defaultVerifierMemberId;
}
