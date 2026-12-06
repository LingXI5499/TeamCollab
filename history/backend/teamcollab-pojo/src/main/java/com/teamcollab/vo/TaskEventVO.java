package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 任务事件
@Data
public class TaskEventVO {

    private Long id;
    private String eventType;
    private Long operatorId;
    private String operatorName;
    private String beforeValue;
    private String afterValue;
    private String detail;
    private LocalDateTime createTime;
}
