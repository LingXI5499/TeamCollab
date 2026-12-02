package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.RefundOrderEntity;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

// 退款单数据访问。SQL 见 resources/mapper/billing/RefundOrderMapper.xml。
// 同单只能有一笔在途退款：靠数据库生成列 active_slot + uk_order_active 兜底，
// 所以这里没有"查一下有没有在途"再插入的写法——并发下那种写法挡不住，
// 直接插入让唯一键报错才是可靠做法（Service 捕获重复键转 409）。
public interface RefundOrderMapper {

    int insert(RefundOrderEntity refund);

    // 租户域按单号查（带租户隔离）
    RefundOrderEntity selectByRefundNo(@Param("refundNo") String refundNo);

    // 平台域按单号查（客服/超管跨租户处理）
    @InterceptorIgnore(tenantLine = "true")
    RefundOrderEntity selectByRefundNoAcrossTenant(@Param("refundNo") String refundNo);

    RefundOrderEntity selectById(@Param("id") Long id);

    // 对账：按渠道退款流水号找退款单
    @InterceptorIgnore(tenantLine = "true")
    RefundOrderEntity selectByRefundTradeNoAcrossTenant(@Param("refundTradeNo") String refundTradeNo);

    // 租户自己的退款列表
    List<RefundOrderEntity> selectPage(@Param("status") String status,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    long countPage(@Param("status") String status);

    // 平台退款工作台：跨租户
    @InterceptorIgnore(tenantLine = "true")
    List<RefundOrderEntity> selectPlatformPage(@Param("tenantId") Long tenantId,
                                               @Param("status") String status,
                                               @Param("offset") int offset,
                                               @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countPlatformPage(@Param("tenantId") Long tenantId,
                           @Param("status") String status);

    // 某订单的在途退款（APPLIED/REVIEWING/APPROVED/REFUNDING），用于展示与拦截
    List<RefundOrderEntity> selectActiveByOrderNo(@Param("orderNo") String orderNo);

    // 已发生（含在途）的退款总额，用于"退款不得超过实付"的校验
    @InterceptorIgnore(tenantLine = "true")
    BigDecimal sumRefundedByOrder(@Param("orderNo") String orderNo);

    // 初审：只允许 REVIEWING/APPLIED → APPROVED/REJECTED，带状态条件天然防并发
    int finishReview(@Param("id") Long id,
                     @Param("reviewerId") Long reviewerId,
                     @Param("toStatus") String toStatus,
                     @Param("rejectReason") String rejectReason);

    // 终审：写终审人与最终金额
    int finishApprove(@Param("id") Long id,
                      @Param("approverId") Long approverId,
                      @Param("refundAmount") BigDecimal refundAmount,
                      @Param("toStatus") String toStatus,
                      @Param("rejectReason") String rejectReason);

    // 渠道退款已发起
    int markRefunding(@Param("id") Long id, @Param("refundTradeNo") String refundTradeNo);

    // 渠道退款成功
    int markRefunded(@Param("id") Long id, @Param("refundTradeNo") String refundTradeNo);

    int markFailed(@Param("id") Long id, @Param("reason") String reason);

    // 乐观锁递增，供详情页展示"别人改过了"
    int increaseVersion(@Param("id") Long id, @Param("version") int version);
}
