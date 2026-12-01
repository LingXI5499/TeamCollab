package com.teamcollab.vo;

import lombok.Data;

// 任务依赖边
@Data
public class TaskDependencyVO {

    private Long id;
    private Long taskId;
    private Long dependsOnTaskId;
    private String dependencyType;
    private Integer lagDays;
}
