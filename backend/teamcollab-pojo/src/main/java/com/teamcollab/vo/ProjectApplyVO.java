package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 项目申请单
@Data
public class ProjectApplyVO {

    private Long id;
    private String applyNo;
    private String projectName;
    private String goal;
    private Long templateId;
    private Integer memberCount;
    private Long applicantId;
    private String applicantName;
    private String status;
    private String rejectReason;
    private Long projectId;
    private LocalDateTime applyTime;
}
