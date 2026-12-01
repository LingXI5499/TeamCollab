package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 周计划（工作台主线）
@Data
public class WeekPlanVO {

    private Long id;
    private Long projectId;
    private String projectName;
    private Long memberId;
    private String memberName;
    private LocalDate weekStart;
    private LocalDate weekEnd;
    private String content;
    private BigDecimal plannedHours;
    private BigDecimal capacityHours;
    private String status;
    private Integer version;
    private List<PlanItemVO> items;
}
