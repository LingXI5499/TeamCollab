package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 当前权益出参。
// 只暴露 tenant_subscription 最新 ACTIVE 快照的字段——这是"能给什么"的唯一口径，
// 订单状态只影响账单展示，不影响权益。
@Data
public class SubscriptionVO {

    private Long id;

    private Integer seq;

    private String planCode;

    private Integer planVersion;

    private Integer seatLimit;

    private Integer projectLimit;

    private String featureJson;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private String status;

    private String sourceOrderNo;

    private LocalDateTime createTime;

    // 距到期的天数，负数表示已过期，前端据此显示续费提醒
    private Long daysToExpire;
}
