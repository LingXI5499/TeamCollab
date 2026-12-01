package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;

// 项目列表/详情
@Data
public class ProjectVO {

    private Long id;
    private String projectCode;
    private String projectName;
    private String goal;
    private String description;
    private Long templateId;
    private String industry;
    private Long ownerMemberId;
    private String ownerName;
    private LocalDate startDate;
    private LocalDate endDate;
    private String verifierPolicy;
    private Long defaultVerifierMemberId;
    private String status;
    private Integer phaseCount;
    private Integer taskCount;
    private Integer doneTaskCount;
}
