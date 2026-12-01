package com.teamcollab.service.billing;

import com.teamcollab.dto.RefundApplyDTO;
import com.teamcollab.dto.RefundApproveDTO;
import com.teamcollab.dto.RefundNotifyDTO;
import com.teamcollab.dto.RefundReviewDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.RefundVO;

import java.math.BigDecimal;

// 退款服务：申请 → 客服初审 → 超管终审 → 渠道退回。
// 三条不可让的底线：
//   1) 退款金额服务端重算，且累计不超过订单实付
//   2) 初审人 ≠ 终审人（数据库 chk_refund_three_sep 兜底）
//   3) 同一订单同时只有一笔在途退款（uk_order_active 兜底）
public interface RefundService {

    // 租户成员申请（组长/管理员）
    RefundVO apply(RefundApplyDTO dto);

    // 客服代客户申请：申请人主体记为 PLATFORM_ADMIN
    RefundVO applyBySupport(RefundApplyDTO dto);

    // 客服初审：核事实，不改金额
    RefundVO review(String refundNo, RefundReviewDTO dto);

    // 超管终审：定金额并发起原路退回
    RefundVO approve(String refundNo, RefundApproveDTO dto);

    PageResult<RefundVO> myRefunds(String status, int page, int size);

    PageResult<RefundVO> platformRefunds(Long tenantId, String status, int page, int size);

    RefundVO detail(String refundNo);

    // 渠道退款回调：钱真正到账后置 REFUNDED 并回收权益
    void handleNotify(RefundNotifyDTO dto);

    // 某订单当前可退上限（已退 + 在途之后还剩多少），前端展示用
    BigDecimal refundableAmount(String orderNo);
}
