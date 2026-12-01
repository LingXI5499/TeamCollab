package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 延期申请
@Data
public class TaskDelayApplyVO {

    private Long id;
    private String applyNo;
    private Long taskId;
    private Long applicantId;
    private LocalDate originalDue;
    private LocalDate newDue;
    private Integer delayDays;
    private Integer applyTimes;
    private String reason;
    private String remedyPlan;
    private Long approverId;
    private String status;
    private String rejectReason;
    private LocalDateTime appliedTime;
    private LocalDateTime approvedTime;
}
