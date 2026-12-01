package com.teamcollab.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 创建任务入参：至少 1 条必选完成条件
@Data
public class TaskCreateDTO {

    @NotNull(message = "项目不能为空")
    private Long projectId;

    private Long phaseId;

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 200, message = "任务标题不能超过 200 字")
    private String taskTitle;

    private String taskDesc;

    @NotNull(message = "任务负责人不能为空")
    private Long assigneeId;

    private Long verifierId;

    private String priority;

    private LocalDate dueDate;

    private BigDecimal estimateHours;

    private String labels;

    private List<Long> collaboratorIds;

    @Valid
    @NotEmpty(message = "至少填写一条完成条件")
    private List<TaskConditionDTO> conditions;
}
