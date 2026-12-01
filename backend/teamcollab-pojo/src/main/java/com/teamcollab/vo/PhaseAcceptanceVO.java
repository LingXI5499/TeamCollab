package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 阶段验收单
@Data
public class PhaseAcceptanceVO {

    private Long id;
    private Long phaseId;
    private Integer round;
    private Long applicantId;
    private String applicantName;
    private Long approverId;
    private String result;
    private String reason;
    private LocalDateTime appliedAt;
    private LocalDateTime approvedAt;
}
