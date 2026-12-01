package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

// 退款回调入参。渠道退款是异步的，这里接收"钱已经退到客户账上"的通知。
// 与支付回调同样：先验签，再按 (channel, refund_trade_no) 幂等。
@Data
public class RefundNotifyDTO {

    @NotBlank(message = "退款单号不能为空")
    private String refundNo;

    @NotBlank(message = "支付渠道不能为空")
    private String channel;

    @NotBlank(message = "渠道退款流水号不能为空")
    private String refundTradeNo;

    @NotNull(message = "退款金额不能为空")
    private BigDecimal amount;

    // SUCCESS / FAIL
    @NotBlank(message = "回调状态不能为空")
    private String status;

    @NotBlank(message = "签名不能为空")
    private String sign;

    private Long timestamp;
}
