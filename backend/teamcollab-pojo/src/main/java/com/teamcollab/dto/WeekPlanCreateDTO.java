package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

// 新建周计划：成员 × 项目 × 周一唯一
@Data
public class WeekPlanCreateDTO {

    @NotNull(message = "项目不能为空")
    private Long projectId;

    private Long phaseId;

    @NotNull(message = "成员不能为空")
    private Long memberId;

    @NotNull(message = "周起始日期不能为空")
    private LocalDate weekStart;

    private String content;

    private BigDecimal plannedHours;

    private BigDecimal capacityHours;
}
