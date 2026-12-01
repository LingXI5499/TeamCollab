package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 券核销。对应 coupon_redemption。
// 下单先 LOCKED 锁券，支付成功转 USED，订单关闭/超时转 RELEASED。
// (coupon_id, order_no) 唯一：同一张券在同一单上只能核销一次。
@Data
@TableName("coupon_redemption")
public class CouponRedemptionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long couponId;

    private Long tenantId;

    private String orderNo;

    // LOCKED / USED / RELEASED
    private String status;

    private LocalDateTime lockedAt;

    private LocalDateTime usedAt;

    private LocalDateTime createTime;
}
