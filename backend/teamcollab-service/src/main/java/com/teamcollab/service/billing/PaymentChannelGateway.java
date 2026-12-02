package com.teamcollab.service.billing;

import java.math.BigDecimal;

// 支付渠道网关。把"验签、发起退款、查单"这三件与具体渠道强相关的事隔离出来。
// 现在挂的是内置的 HMAC 签名实现（够本地联调与单测），接微信/支付宝时只替换实现，
// 回调服务、退款服务、幂等逻辑都不动。
public interface PaymentChannelGateway {

    // 校验回调签名与时间戳。返回 false 表示验签不通过，回调必须丢弃并留痕。
    boolean verifyNotify(String channel, String orderNo, String tradeNo,
                         BigDecimal amount, Long timestamp, String sign);

    // 发起退款，返回渠道退款流水号。
    // 真实渠道是异步的：这里返回流水号后状态置 REFUNDING，等回调再置 REFUNDED。
    String refund(String channel, String refundNo, String orderNo, BigDecimal amount);

    // 渠道是否支持该支付方式；不支持时下单直接报错，避免生成一堆永远付不了的单
    boolean supports(String channel);
}
