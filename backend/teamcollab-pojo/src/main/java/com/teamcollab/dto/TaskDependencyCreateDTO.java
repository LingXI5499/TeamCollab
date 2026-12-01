package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 添加任务依赖：dependsOnTaskId 为前置任务
@Data
public class TaskDependencyCreateDTO {

    @NotNull(message = "前置任务不能为空")
    private Long dependsOnTaskId;

    // FS / SS / FF
    private String dependencyType;

    private Integer lagDays;
}
