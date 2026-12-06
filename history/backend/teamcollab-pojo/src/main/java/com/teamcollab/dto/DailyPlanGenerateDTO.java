package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

// 从周计划生成本人日计划
@Data
public class DailyPlanGenerateDTO {

    @NotNull(message = "周计划不能为空")
    private Long weekPlanId;

    @NotNull(message = "日期不能为空")
    private LocalDate planDate;
}
