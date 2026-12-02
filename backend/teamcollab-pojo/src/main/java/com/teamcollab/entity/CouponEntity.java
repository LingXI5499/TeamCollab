package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 优惠券定义。对应 coupon。
// 券抵扣金额只在服务端算：满减看面额，折扣看系数并受 max_discount 封顶。
@Data
@TableName("coupon")
public class CouponEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String code;

    // AMOUNT 满减 / PERCENT 折扣
    private String couponType;

    // 面额或折扣系数（0.85 表示八五折）
    private BigDecimal discountValue;

    private BigDecimal minAmount;

    private BigDecimal maxDiscount;

    // 适用套餐数组，JSON 字符串
    private String appliesTo;

    private Integer quota;

    private Integer used;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    // ACTIVE / DISABLED / EXPIRED
    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
