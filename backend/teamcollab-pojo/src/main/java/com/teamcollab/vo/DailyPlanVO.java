package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 日计划
@Data
public class DailyPlanVO {

    private Long id;
    private Long weekPlanId;
    private Long memberId;
    private String memberName;
    private LocalDate planDate;
    private String content;
    private String report;
    private BigDecimal plannedHours;
    private BigDecimal actualHours;
    private String status;
    private Integer version;
    private List<PlanItemVO> items;
}
