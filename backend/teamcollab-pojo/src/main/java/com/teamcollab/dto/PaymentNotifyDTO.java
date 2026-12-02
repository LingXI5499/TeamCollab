package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

// 支付回调入参（渠道路由到本接口）。
// 真实接入时这里是渠道原始报文，验签用 sign；本项目的支付渠道适配器由
// PaymentChannelGateway 抽象，当前实现为"签名 = HMAC-SHA256(orderNo|tradeNo|amount|secret)"，
// 换成微信/支付宝时只替换 Gateway 实现，回调服务与幂等逻辑不动。
@Data
public class PaymentNotifyDTO {

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    @NotBlank(message = "支付渠道不能为空")
    private String channel;

    @NotBlank(message = "渠道流水号不能为空")
    private String tradeNo;

    @NotNull(message = "回调金额不能为空")
    private BigDecimal amount;

    private String currency;

    // 回调状态：SUCCESS 才记账，其它状态只留痕
    @NotBlank(message = "回调状态不能为空")
    private String status;

    // 渠道签名
    @NotBlank(message = "签名不能为空")
    private String sign;

    // 渠道时间戳（毫秒），用于防重放，允许 5 分钟偏差
    private Long timestamp;
}
