package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 任务事件流，只追加不更新，对应 task_event
@Data
@TableName("task_event")
public class TaskEventEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long taskId;
    private String eventType;
    private Long operatorId;
    private String beforeValue;
    private String afterValue;
    private String detail;
    private LocalDateTime createTime;
}
