package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 改派任务负责人
@Data
public class TaskAssignDTO {

    @NotNull(message = "负责人不能为空")
    private Long assigneeId;

    private Integer version;
}
