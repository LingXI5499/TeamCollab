package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;

// 租户可用性：只有已启用且已购买有效套餐的团队才能进入业务功能
@Data
public class TenantAccessVO {

    private boolean canUse;

    // 不可用原因：TENANT_DISABLED / NO_SUBSCRIPTION / EXPIRED
    private String reason;

    private String tenantStatus;

    private String billingStatus;

    private String planCode;

    private Integer seatLimit;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private Long daysToExpire;

    // 是否存在待支付订单，前端据此引导到订单页
    private boolean hasPendingOrder;

    private String pendingOrderNo;

    private String message;
}
