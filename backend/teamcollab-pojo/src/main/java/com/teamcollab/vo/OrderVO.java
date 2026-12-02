package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 订单出参。四条金额字段都带上，前端要能对上账：
// 小计 - 折扣 - 券 = 应付，少一个前端就得自己反推。
@Data
public class OrderVO {

    private Long id;

    private String orderNo;

    private Long tenantId;

    private String orderType;

    private String planCode;

    private Integer planVersion;

    private Integer billingMonths;

    private Integer seatCount;

    private BigDecimal seatUnitPrice;

    private Integer extraSeatCount;

    private BigDecimal subtotal;

    private BigDecimal discount;

    private BigDecimal couponAmount;

    private BigDecimal taxAmount;

    private BigDecimal amount;

    private BigDecimal payableAmount;

    private String currency;

    private String channel;

    private String tradeNo;

    private String status;

    private String grantStatus;

    private LocalDateTime paidTime;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private LocalDateTime createTime;

    // 累计已退金额，退款页面与客服排障要看
    private BigDecimal refundedAmount;
}
