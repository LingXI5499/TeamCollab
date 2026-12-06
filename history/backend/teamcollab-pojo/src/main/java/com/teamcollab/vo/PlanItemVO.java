package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;

// 计划条目
@Data
public class PlanItemVO {

    private Long id;
    private String planLevel;
    private Long planId;
    private Long taskId;
    private String taskTitle;
    private String taskStatus;
    private Long memberId;
    private String memberName;
    private BigDecimal plannedHours;
    private BigDecimal actualHours;
    private Integer sortNo;
}
