package com.teamcollab.controller.billing;

import com.teamcollab.dto.PaymentNotifyDTO;
import com.teamcollab.service.billing.PaymentService;
import com.teamcollab.vo.PaymentNotifyResultVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 支付渠道回调入口。
// 这个接口<b>没有登录态</b>（渠道不会带 JWT），身份靠签名校验：
//   /api/payment-notifies 已在 SecurityConfig 与 JwtAuthenticationFilter 的白名单里，
//   安全性完全由 PaymentChannelGateway.verifyNotify 保证。
// 返回 success=false 时渠道会重推，所以只有"确实没处理成功"才回 false。
@RestController
@RequestMapping("/api/payment-notifies")
public class PaymentNotifyController {

    private final PaymentService paymentService;

    public PaymentNotifyController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public PaymentNotifyResultVO notify(@Valid @RequestBody PaymentNotifyDTO dto) {
        return paymentService.handleNotify(dto);
    }
}
