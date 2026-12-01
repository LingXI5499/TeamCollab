package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.RefundApplyDTO;
import com.teamcollab.dto.RefundApproveDTO;
import com.teamcollab.dto.RefundReviewDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.RefundService;
import com.teamcollab.vo.RefundVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 平台退款接口：客服初审 + 超管终审 + 客服代客户申请。
// 权限码口径：
//   platform:order:refund:review  客服（核事实）
//   platform:order:refund:approve 超管独有（定金额）
// 两个码不同人持有是"初审 ≠ 终审"的第一道保障，数据库 CHECK 是第二道。
@RestController
@RequestMapping("/api/platform/refunds")
public class PlatformRefundController {

    private final RefundService refundService;

    public PlatformRefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @GetMapping
    @RequirePerm("platform:order:view")
    public PageResult<RefundVO> list(@RequestParam(required = false) Long tenantId,
                                     @RequestParam(required = false) String status,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return refundService.platformRefunds(tenantId, status, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    @GetMapping("/{refundNo}")
    @RequirePerm("platform:order:view")
    public RefundVO detail(@PathVariable String refundNo) {
        return refundService.detail(refundNo);
    }

    // 客服代客户申请（客户打电话来，客服代为发起）
    @PostMapping
    @RequirePerm("platform:order:refund:review")
    public RefundVO applyForTenant(@Valid @RequestBody RefundApplyDTO dto) {
        return refundService.applyBySupport(dto);
    }

    // 初审：核订单有效性、凭证、是否已开票，不改金额
    @PostMapping("/{refundNo}/review")
    @RequirePerm("platform:order:refund:review")
    public RefundVO review(@PathVariable String refundNo, @Valid @RequestBody RefundReviewDTO dto) {
        return refundService.review(refundNo, dto);
    }

    // 终审：定金额并发起原路退回
    @PostMapping("/{refundNo}/approve")
    @RequirePerm("platform:order:refund:approve")
    public RefundVO approve(@PathVariable String refundNo, @Valid @RequestBody RefundApproveDTO dto) {
        return refundService.approve(refundNo, dto);
    }
}
