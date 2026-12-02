package com.teamcollab.controller.billing;

import com.teamcollab.dto.RefundNotifyDTO;
import com.teamcollab.service.billing.RefundService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 退款渠道回调入口。与支付回调一样免登录，靠签名校验身份。
// 内置网关是同步退款的，接真实渠道后才会真正用到这个接口。
@RestController
@RequestMapping("/api/refund-notifies")
public class RefundNotifyController {

    private final RefundService refundService;

    public RefundNotifyController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping
    public void notify(@Valid @RequestBody RefundNotifyDTO dto) {
        refundService.handleNotify(dto);
    }
}
