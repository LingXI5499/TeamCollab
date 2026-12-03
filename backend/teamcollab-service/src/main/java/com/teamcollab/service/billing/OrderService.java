package com.teamcollab.service.billing;

import com.teamcollab.dto.OrderCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.OrderVO;

import java.math.BigDecimal;

// 订单服务。
// 下单的关键点不是"插一行"，而是把金额算对：
//   小计 = 月价×月数 + 超席单价×超席数×月数
//   折扣 = 年付（≥12 个月）按 year_discount 折算
//   应付 = 小计 - 折扣 - 券抵扣，且不得为负
// 前端传来的任何金额都不采信，全部服务端重算。
public interface OrderService {

    // 租户下单；幂等键相同返回同一张单
    OrderVO create(OrderCreateDTO dto);

    // 平台代客户下单：固定套餐，只传租户；幂等键可选
    OrderVO createForTenant(Long tenantId, String idempotencyKey);

    // 本租户订单列表
    PageResult<OrderVO> myOrders(String status, String orderType, int page, int size);

    // 订单详情（含累计已退金额）
    OrderVO detail(String orderNo);

    // 平台运营：跨租户订单列表
    PageResult<OrderVO> platformOrders(Long tenantId, String status, String orderType, int page, int size);

    // 平台关单：只允许 CREATED/PENDING，关单释放锁定的券
    void close(Long id);

    // 供退款服务校验：这笔订单已退 + 在途合计
    BigDecimal refundedAmount(String orderNo);
}
