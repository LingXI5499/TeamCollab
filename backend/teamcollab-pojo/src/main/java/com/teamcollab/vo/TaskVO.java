package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 任务列表项
@Data
public class TaskVO {

    private Long id;
    private Long projectId;
    private String projectName;
    private String taskNo;
    private Long phaseId;
    private String phaseName;
    private String taskTitle;
    private Long assigneeId;
    private String assigneeName;
    private Long verifierId;
    private String verifierName;
    private String priority;
    private String status;
    private LocalDate dueDate;
    private BigDecimal estimateHours;
    private BigDecimal actualHours;
    private String blockedReason;
    private LocalDateTime submittedAt;
    private LocalDateTime completedAt;
    private Integer version;
    private LocalDateTime createTime;
}
