package com.teamcollab.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 修改任务入参：条件整体覆盖，带乐观锁版本
@Data
public class TaskUpdateDTO {

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 200, message = "任务标题不能超过 200 字")
    private String taskTitle;

    private String taskDesc;

    private Long phaseId;

    private String priority;

    private LocalDate dueDate;

    private BigDecimal estimateHours;

    private String labels;

    @Valid
    private List<TaskConditionDTO> conditions;

    private Integer version;
}
