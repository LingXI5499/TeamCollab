package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.CouponEntity;
import org.apache.ibatis.annotations.Param;

// 优惠券定义数据访问。SQL 见 resources/mapper/billing/CouponMapper.xml。
// coupon 无 tenant_id，属平台级表，已在 ignore-tables 中声明。
public interface CouponMapper {

    CouponEntity selectByCode(@Param("code") String code);

    CouponEntity selectById(@Param("id") Long id);

    // 占用一张券的额度：quota=0 表示不限量；条件更新保证并发下不会超发
    int occupyQuota(@Param("id") Long id);

    // 订单关闭/退款时退回额度
    int releaseQuota(@Param("id") Long id);

    int insert(CouponEntity coupon);
}
