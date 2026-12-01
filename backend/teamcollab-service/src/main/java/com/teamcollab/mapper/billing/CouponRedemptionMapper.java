package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.CouponRedemptionEntity;
import org.apache.ibatis.annotations.Param;

// 券核销数据访问。SQL 见 resources/mapper/billing/CouponRedemptionMapper.xml。
// uk_coupon_order(coupon_id, order_no) 唯一：同一张券在同一单上只能核销一次。
public interface CouponRedemptionMapper {

    int insert(CouponRedemptionEntity redemption);

    CouponRedemptionEntity selectByCouponOrder(@Param("couponId") Long couponId,
                                               @Param("orderNo") String orderNo);

    // 支付成功：LOCKED → USED
    int markUsed(@Param("orderNo") String orderNo);

    // 订单关闭/超时：LOCKED → RELEASED，把券还给客户
    int release(@Param("orderNo") String orderNo);
}
