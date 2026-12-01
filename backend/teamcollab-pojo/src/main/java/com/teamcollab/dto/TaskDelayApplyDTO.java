package com.teamcollab.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

// 延期申请：单次≤7 天、累计≤2 次由服务端校验
@Data
public class TaskDelayApplyDTO {

    @NotNull(message = "新的截止日期不能为空")
    @Future(message = "新的截止日期必须晚于今天")
    private LocalDate newDue;

    @NotBlank(message = "延期原因不能为空")
    private String reason;

    // 任务已逾期时必须填写补救计划
    private String remedyPlan;
}
