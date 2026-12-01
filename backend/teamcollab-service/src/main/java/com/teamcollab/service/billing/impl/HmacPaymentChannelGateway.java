package com.teamcollab.service.billing.impl;

import com.teamcollab.service.billing.PaymentChannelGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Set;

// 支付渠道网关的内置实现。
// 签名规则：HMAC-SHA256(orderNo|tradeNo|amount|timestamp, secret)，十六进制小写。
// 这是为了让"验签"这条链路真实可测；换真实渠道时实现同一接口即可。
@Service
public class HmacPaymentChannelGateway implements PaymentChannelGateway {

    private static final Logger log = LoggerFactory.getLogger(HmacPaymentChannelGateway.class);

    // 支持的渠道，FREE 用于 0 元单（试用/赠送），不走真实支付
    private static final Set<String> CHANNELS = Set.of("WECHAT", "ALIPAY", "BANK", "FREE");

    // 回调时间戳允许的偏差：5 分钟。超过视为重放
    private static final long MAX_SKEW_MILLIS = 5 * 60 * 1000L;

    private final String secret;

    public HmacPaymentChannelGateway(@Value("${teamcollab.payment.secret:teamcollab-dev-pay-secret}") String secret) {
        this.secret = secret;
    }

    @Override
    public boolean verifyNotify(String channel, String orderNo, String tradeNo,
                                BigDecimal amount, Long timestamp, String sign) {
        if (!CHANNELS.contains(channel)) {
            log.warn("未知支付渠道 channel={}", channel);
            return false;
        }
        if (timestamp == null || Math.abs(System.currentTimeMillis() - timestamp) > MAX_SKEW_MILLIS) {
            // 时间戳缺失或偏差过大：拒绝，防止旧报文被重放
            log.warn("回调时间戳非法 orderNo={} timestamp={}", orderNo, timestamp);
            return false;
        }
        // 金额参与签名时统一到 2 位小数，避免 398.3 与 398.30 算出不同签名
        String amountText = amount == null ? "0.00" : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
        String plain = orderNo + "|" + tradeNo + "|" + amountText + "|" + timestamp;
        String expected = hmac(plain);
        boolean ok = constantTimeEquals(expected, sign);
        if (!ok) {
            log.warn("回调验签失败 orderNo={} channel={} tradeNo={}", orderNo, channel, tradeNo);
        }
        return ok;
    }

    @Override
    public String refund(String channel, String refundNo, String orderNo, BigDecimal amount) {
        // 真实渠道这里会调退款接口；本地实现生成一个可追溯的流水号，
        // 状态由 Service 置 REFUNDING，等退款回调置 REFUNDED。
        String prefix = "FREE".equals(channel) ? "FREERF" : "WXRF";
        return prefix + refundNo.replace("RF-", "") + "-" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    @Override
    public boolean supports(String channel) {
        return CHANNELS.contains(channel);
    }

    // HMAC-SHA256 十六进制小写
    private String hmac(String plain) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            // 签名算不出来属于配置/环境问题，直接抛出让回调失败，不要静默放行
            throw new IllegalStateException("回调签名计算失败", e);
        }
    }

    // 定长比较：避免签名被逐字节试探
    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
