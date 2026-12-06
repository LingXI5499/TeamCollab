package com.teamcollab.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

// 任务详情：条件 + 事件时间线
@Data
@EqualsAndHashCode(callSuper = true)
public class TaskDetailVO extends TaskVO {

    private String taskDesc;
    private String labels;
    private Long creatorId;
    private String creatorName;
    private String rejectReason;
    private List<TaskConditionVO> conditions;
    private List<TaskEventVO> events;
    private List<Long> collaboratorIds;
}
