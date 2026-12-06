package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.RefundApplyDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.RefundService;
import com.teamcollab.vo.RefundVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

// 租户退款接口：申请、我的退款、可退金额查询。
// 客服初审与超管终审在平台域（PlatformRefundController），租户看不到这两个动作。
@RestController
@RequestMapping("/api/billing/refunds")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    // 申请退款：申请人主体固定为 TEAM_MEMBER，金额由服务端重算
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("team:billing:pay")
    public RefundVO apply(@Valid @RequestBody RefundApplyDTO dto) {
        return refundService.apply(dto);
    }

    @GetMapping
    @RequirePerm("team:billing:view")
    public PageResult<RefundVO> list(@RequestParam(required = false) String status,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return refundService.myRefunds(status, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    @GetMapping("/{refundNo}")
    @RequirePerm("team:billing:view")
    public RefundVO detail(@PathVariable String refundNo) {
        return refundService.detail(refundNo);
    }

    // 这笔订单现在还能退多少：申请页面先展示，避免客户填了却被拒
    @GetMapping("/refundable")
    @RequirePerm("team:billing:view")
    public BigDecimal refundable(@RequestParam String orderNo) {
        return refundService.refundableAmount(orderNo);
    }
}
