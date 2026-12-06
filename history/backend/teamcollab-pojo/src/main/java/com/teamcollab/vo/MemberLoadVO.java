package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;

// 成员负载（周计划统计）
@Data
public class MemberLoadVO {

    private Long memberId;
    private String memberName;
    private BigDecimal plannedHours;
    private BigDecimal actualHours;
    private Integer taskCount;
    private Integer doneCount;
    private Integer overdueCount;
}
