package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 订阅订单数据访问。SQL 见 resources/mapper/billing/SubscriptionOrderMapper.xml。
// 大多数查询走自动租户隔离；只有支付回调、平台运营列表这类"没有租户上下文"的入口
// 显式跳过拦截器（@InterceptorIgnore）——这类方法只能在平台权限或回调验签通过后调用。
public interface SubscriptionOrderMapper {

    int insert(SubscriptionOrderEntity order);

    // 租户域按单号查（带租户隔离，跨租户查不到）
    SubscriptionOrderEntity selectByOrderNo(@Param("orderNo") String orderNo);

    // 当前租户最近一笔待支付订单：访问门槛用它引导 BOSS 去支付
    SubscriptionOrderEntity selectLatestPendingByTenant(@Param("tenantId") Long tenantId);

    // 支付回调入口：回调没有登录态，先按单号定位订单，再 runAs 到该租户继续处理
    @InterceptorIgnore(tenantLine = "true")
    SubscriptionOrderEntity selectByOrderNoAcrossTenant(@Param("orderNo") String orderNo);

    // 下单幂等：同一个幂等键只能成一单
    @InterceptorIgnore(tenantLine = "true")
    SubscriptionOrderEntity selectByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    // 平台按主键查（运营后台列表点进来的是 id 不是单号）
    @InterceptorIgnore(tenantLine = "true")
    SubscriptionOrderEntity selectById(@Param("id") Long id);

    // 对账：按渠道流水号找订单，渠道账单里只有流水号
    @InterceptorIgnore(tenantLine = "true")
    SubscriptionOrderEntity selectByTradeNoAcrossTenant(@Param("tradeNo") String tradeNo);

    // 对账：某渠道在时间窗内已支付的订单（用于发现"订单有、账单没有"）
    @InterceptorIgnore(tenantLine = "true")
    List<SubscriptionOrderEntity> selectPaidInWindow(@Param("channel") String channel,
                                                     @Param("from") LocalDateTime from,
                                                     @Param("to") LocalDateTime to);

    // 租户订单列表（本租户）
    List<SubscriptionOrderEntity> selectPage(@Param("status") String status,
                                             @Param("orderType") String orderType,
                                             @Param("offset") int offset,
                                             @Param("size") int size);

    long countPage(@Param("status") String status,
                   @Param("orderType") String orderType);

    // 平台运营列表：跨租户，可按租户筛选
    @InterceptorIgnore(tenantLine = "true")
    List<SubscriptionOrderEntity> selectPlatformPage(@Param("tenantId") Long tenantId,
                                                     @Param("status") String status,
                                                     @Param("orderType") String orderType,
                                                     @Param("offset") int offset,
                                                     @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countPlatformPage(@Param("tenantId") Long tenantId,
                           @Param("status") String status,
                           @Param("orderType") String orderType);

    // 置为已支付：带上"当前状态"作为条件，重复回调时第二次更新影响 0 行
    int markPaid(@Param("orderNo") String orderNo,
                 @Param("channel") String channel,
                 @Param("tradeNo") String tradeNo,
                 @Param("paidTime") LocalDateTime paidTime,
                 @Param("periodStart") LocalDate periodStart,
                 @Param("periodEnd") LocalDate periodEnd);

    // 状态机流转：只有处于 fromStatus 才允许改，防止并发把 REFUNDED 改回 PAID
    int updateStatus(@Param("orderNo") String orderNo,
                     @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);

    int updateGrantStatus(@Param("orderNo") String orderNo,
                          @Param("grantStatus") String grantStatus);

    int close(@Param("orderNo") String orderNo);

    // 平台关单按主键（契约是 /api/platform/orders/{id}/close）
    @InterceptorIgnore(tenantLine = "true")
    int closeById(@Param("id") Long id);

    // 期间实收，平台收入指标用（只统计已支付及之后的订单）
    @InterceptorIgnore(tenantLine = "true")
    BigDecimal sumPaidAmount(@Param("tenantId") Long tenantId,
                             @Param("from") LocalDateTime from,
                             @Param("to") LocalDateTime to);
}
