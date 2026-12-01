package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 任务退回 / 阻塞入参
@Data
public class TaskReasonDTO {

    @NotBlank(message = "原因不能为空")
    private String reason;

    private Integer version;
}
