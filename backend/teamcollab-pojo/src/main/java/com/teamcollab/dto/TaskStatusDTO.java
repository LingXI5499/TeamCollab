package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 成员更新任务完成状态：只允许 TODO / DOING / DONE
@Data
public class TaskStatusDTO {

    @NotBlank(message = "任务状态不能为空")
    private String status;

    private Integer version;
}
