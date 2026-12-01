package com.teamcollab.dto;

import lombok.Data;

import java.math.BigDecimal;

// 提交日报（提交后当天锁定）
@Data
public class DailyPlanSubmitDTO {

    private String report;

    private BigDecimal actualHours;

    private Integer version;
}
