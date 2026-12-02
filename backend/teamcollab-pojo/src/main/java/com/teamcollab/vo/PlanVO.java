package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 套餐出参。前端套餐卡片与下单页用同一份数据，避免两处口径不一致。
@Data
public class PlanVO {

    private Long id;

    private String planCode;

    private String planName;

    private BigDecimal monthlyPrice;

    private BigDecimal yearDiscount;

    private Integer seatLimit;

    private BigDecimal seatPrice;

    private Integer projectLimit;

    private Integer auditDays;

    private Integer customRoleLimit;

    private Integer storageGb;

    private Integer apiLimit;

    private Integer trialDays;

    private String featureJson;

    private Integer planVersion;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private Integer status;

    private LocalDateTime updateTime;
}
