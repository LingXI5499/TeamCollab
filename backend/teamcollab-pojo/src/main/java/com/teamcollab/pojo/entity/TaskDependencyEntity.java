package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 任务依赖，对应 task_dependency
@Data
@TableName("task_dependency")
public class TaskDependencyEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private Long taskId;
    private Long dependsOnTaskId;
    private String dependencyType;
    private Integer lagDays;
    private LocalDateTime createTime;
}
