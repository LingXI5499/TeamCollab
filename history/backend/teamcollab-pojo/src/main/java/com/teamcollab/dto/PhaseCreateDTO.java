package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

// 新建/修改阶段入参
@Data
public class PhaseCreateDTO {

    @NotBlank(message = "阶段名称不能为空")
    @Size(max = 64, message = "阶段名称不能超过 64 字")
    private String phaseName;

    private Integer sortNo;

    private LocalDate startDate;

    private LocalDate endDate;

    // 阶段负责人，PHASE_OWNER 策略下由他验收本阶段任务
    private Long ownerMemberId;
}
