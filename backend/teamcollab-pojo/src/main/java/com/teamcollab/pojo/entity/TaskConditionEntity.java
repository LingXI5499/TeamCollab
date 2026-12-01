package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 任务完成条件，对应 task_condition
@Data
@TableName("task_condition")
public class TaskConditionEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long taskId;
    private String content;
    private Integer required;
    private Integer checked;
    private Integer sortNo;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
