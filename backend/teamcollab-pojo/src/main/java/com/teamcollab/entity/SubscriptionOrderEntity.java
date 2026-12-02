package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 订阅订单。对应 subscription_order。
// 金额口径固定：小计 - 折扣 - 券抵扣 = 应付，四条金额字段都非负（chk_order_amount 兜底）。
// 所有金额由服务端重算，前端传来的只作参考。
@Data
@TableName("subscription_order")
public class SubscriptionOrderEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    // 业务单号 ORD-yyyyMMdd-序号，与主键解耦
    private String orderNo;

    private Long tenantId;

    // NEW 新购 / RENEW 续费 / SEAT_EXPAND 扩席
    private String orderType;

    private String planCode;

    private Integer planVersion;

    private Integer billingMonths;

    private Integer seatCount;

    // 下单时的席位单价快照
    private BigDecimal seatUnitPrice;

    private Integer extraSeatCount;

    // 小计 = 月价×月数 + 超席
    private BigDecimal subtotal;

    // 年付折扣金额，退款要按已用周期扣回
    private BigDecimal discount;

    private Long couponId;

    // 券抵扣，退款不退
    private BigDecimal couponAmount;

    private BigDecimal taxAmount;

    // 订单标金额（含税）
    private BigDecimal amount;

    // 应付 = 小计 - 折扣 - 券
    private BigDecimal payableAmount;

    private String currency;

    // WECHAT / ALIPAY / BANK / FREE
    private String channel;

    private String tradeNo;

    // CREATED / PENDING / PAID / EFFECTIVE / REFUNDING / REFUNDED / CLOSED
    private String status;

    // 权益授予状态 PENDING / GRANTED / RETRY / FAILED
    private String grantStatus;

    private Integer grantRetry;

    // 下单幂等键，uk_idem 唯一
    private String idempotencyKey;

    private Integer autoRenew;

    private LocalDateTime paidTime;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer isDeleted;
}
