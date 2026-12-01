package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

// 任务排入周计划/日计划
@Data
public class PlanItemAddDTO {

    @NotNull(message = "任务不能为空")
    private Long taskId;

    private BigDecimal plannedHours;

    private Integer sortNo;
}
