package com.teamcollab.service.billing.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.OrderCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.CouponMapper;
import com.teamcollab.mapper.billing.CouponRedemptionMapper;
import com.teamcollab.mapper.billing.OrderEventMapper;
import com.teamcollab.mapper.billing.RefundOrderMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.pojo.entity.CouponEntity;
import com.teamcollab.pojo.entity.CouponRedemptionEntity;
import com.teamcollab.pojo.entity.OrderEventEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.service.billing.OrderService;
import com.teamcollab.service.billing.PaymentChannelGateway;
import com.teamcollab.service.billing.PaymentService;
import com.teamcollab.service.billing.PlanService;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.OrderVO;
import com.teamcollab.vo.PlanVO;
import com.teamcollab.vo.SubscriptionVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 订单服务实现。
// 事务边界是整个下单用例：金额计算 → 订单落库 → 券锁定 → 事件写入，
// 任何一步失败都整体回滚，不会留下"锁了券却没有订单"的脏数据。
@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    // 年付起算月数：≥12 个月才享受年付折扣
    private static final int ANNUAL_MONTHS = 12;

    private final SubscriptionOrderMapper orderMapper;
    private final OrderEventMapper orderEventMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final CouponMapper couponMapper;
    private final CouponRedemptionMapper couponRedemptionMapper;
    private final PlanService planService;
    private final SubscriptionService subscriptionService;
    private final PaymentService paymentService;
    private final PaymentChannelGateway gateway;
    private final BizNoService bizNoService;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public OrderServiceImpl(SubscriptionOrderMapper orderMapper,
                            OrderEventMapper orderEventMapper,
                            RefundOrderMapper refundOrderMapper,
                            CouponMapper couponMapper,
                            CouponRedemptionMapper couponRedemptionMapper,
                            PlanService planService,
                            SubscriptionService subscriptionService,
                            PaymentService paymentService,
                            PaymentChannelGateway gateway,
                            BizNoService bizNoService,
                            IdGenerator idGenerator,
                            ObjectMapper objectMapper) {
        this.orderMapper = orderMapper;
        this.orderEventMapper = orderEventMapper;
        this.refundOrderMapper = refundOrderMapper;
        this.couponMapper = couponMapper;
        this.couponRedemptionMapper = couponRedemptionMapper;
        this.planService = planService;
        this.subscriptionService = subscriptionService;
        this.paymentService = paymentService;
        this.gateway = gateway;
        this.bizNoService = bizNoService;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO create(OrderCreateDTO dto) {
        Long tenantId = UserContext.tenantId();
        Long memberId = UserContext.get() == null ? null : UserContext.get().getTenantMemberId();

        // 1) 幂等：同一个幂等键重复提交直接返回原单，不新建
        String idempotencyKey = dto.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            SubscriptionOrderEntity existing = orderMapper.selectByIdempotencyKey(idempotencyKey);
            if (existing != null) {
                // 幂等键全局唯一，撞到别的租户的单必须拒绝，不能把别人的订单返回给当前租户
                if (!tenantId.equals(existing.getTenantId())) {
                    throw BusinessException.conflict("幂等键已被占用，请更换后重试");
                }
                return toVO(existing, null);
            }
        }

        // 2) 套餐与渠道校验
        PlanVO plan = planService.requireOnSale(dto.getPlanCode());
        if (!gateway.supports(dto.getChannel())) {
            throw BusinessException.badRequest("不支持的支付渠道：" + dto.getChannel());
        }

        int months = dto.getBillingMonths();
        int seats = dto.getSeatCount();
        int extraSeat = Math.max(0, seats - (plan.getSeatLimit() == null ? 0 : plan.getSeatLimit()));

        // 3) 金额全部服务端重算
        BigDecimal monthly = nvl(plan.getMonthlyPrice());
        BigDecimal seatPrice = nvl(plan.getSeatPrice());
        BigDecimal subtotal = monthly.multiply(BigDecimal.valueOf(months))
                .add(seatPrice.multiply(BigDecimal.valueOf(extraSeat)).multiply(BigDecimal.valueOf(months)))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal yearDiscount = plan.getYearDiscount();
        if (months >= ANNUAL_MONTHS && yearDiscount != null
                && yearDiscount.compareTo(BigDecimal.ZERO) > 0
                && yearDiscount.compareTo(BigDecimal.ONE) < 0) {
            discount = subtotal.multiply(BigDecimal.ONE.subtract(yearDiscount)).setScale(2, RoundingMode.HALF_UP);
        }

        CouponEntity coupon = null;
        BigDecimal couponAmount = BigDecimal.ZERO;
        if (dto.getCouponCode() != null && !dto.getCouponCode().isBlank()) {
            coupon = requireUsableCoupon(dto.getCouponCode(), subtotal, plan.getPlanCode());
            couponAmount = calcCouponAmount(coupon, subtotal);
        }

        BigDecimal payable = subtotal.subtract(discount).subtract(couponAmount).setScale(2, RoundingMode.HALF_UP);
        if (payable.compareTo(BigDecimal.ZERO) < 0) {
            // 券把订单抵成负数没有意义，最低 0 元
            payable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // 4) 服务期：续费从上一期结束的次日起算，避免与上一期重叠或留空档
        LocalDate[] period = resolvePeriod(tenantId, dto.getOrderType(), months);

        // 5) 订单落库
        SubscriptionOrderEntity order = new SubscriptionOrderEntity();
        order.setId(idGenerator.nextId());
        order.setOrderNo(bizNoService.nextOrderNo());
        order.setTenantId(tenantId);
        order.setOrderType(dto.getOrderType());
        order.setPlanCode(plan.getPlanCode());
        order.setPlanVersion(plan.getPlanVersion());
        order.setBillingMonths(months);
        order.setSeatCount(seats);
        order.setSeatUnitPrice(seatPrice);
        order.setExtraSeatCount(extraSeat);
        order.setSubtotal(subtotal);
        order.setDiscount(discount);
        order.setCouponId(coupon == null ? null : coupon.getId());
        order.setCouponAmount(couponAmount);
        // 税额暂按 0 处理：本项目不做价税分离，开票时按价税合计开
        order.setTaxAmount(BigDecimal.ZERO);
        order.setAmount(payable);
        order.setPayableAmount(payable);
        order.setCurrency("CNY");
        order.setChannel(dto.getChannel());
        order.setStatus(BillingConstants.ORDER_PENDING);
        order.setGrantStatus(BillingConstants.GRANT_PENDING);
        order.setGrantRetry(0);
        order.setIdempotencyKey(idempotencyKey);
        order.setAutoRenew(dto.getAutoRenew() == null ? 0 : dto.getAutoRenew());
        order.setPeriodStart(period[0]);
        order.setPeriodEnd(period[1]);
        orderMapper.insert(order);

        // 6) 锁券：先占额度再写核销记录，占不到直接回滚，不会出现"券还在但单已建"
        if (coupon != null) {
            int occupied = couponMapper.occupyQuota(coupon.getId());
            if (occupied == 0) {
                throw BusinessException.conflict("优惠券已被领完或已停用");
            }
            CouponRedemptionEntity redemption = new CouponRedemptionEntity();
            redemption.setId(idGenerator.nextId());
            redemption.setCouponId(coupon.getId());
            redemption.setTenantId(tenantId);
            redemption.setOrderNo(order.getOrderNo());
            redemption.setStatus("LOCKED");
            redemption.setLockedAt(LocalDateTime.now());
            couponRedemptionMapper.insert(redemption);
        }

        // 7) 事件时间线
        appendEvent(order, "CREATE", null, BillingConstants.ORDER_PENDING,
                BillingConstants.OPERATOR_TENANT_MEMBER, memberId,
                Map.of("payableAmount", payable.toPlainString(), "seats", seats, "months", months));

        // 8) 0 元单不需要渠道支付，直接内部结算（赠送/试用/全额券抵扣）
        if (payable.compareTo(BigDecimal.ZERO) == 0) {
            log.info("0 元订单直接结算 orderNo={}", order.getOrderNo());
            paymentService.settleFreeOrder(order.getOrderNo());
        }

        return detail(order.getOrderNo());
    }

    @Override
    public PageResult<OrderVO> myOrders(String status, String orderType, int page, int size) {
        int offset = (page - 1) * size;
        List<SubscriptionOrderEntity> rows = orderMapper.selectPage(status, orderType, offset, size);
        long total = orderMapper.countPage(status, orderType);
        List<OrderVO> items = new ArrayList<>(rows.size());
        for (SubscriptionOrderEntity row : rows) {
            items.add(toVO(row, null));
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    public OrderVO detail(String orderNo) {
        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        return toVO(order, refundOrderMapper.sumRefundedByOrder(orderNo));
    }

    @Override
    public PageResult<OrderVO> platformOrders(Long tenantId, String status, String orderType, int page, int size) {
        int offset = (page - 1) * size;
        List<SubscriptionOrderEntity> rows = orderMapper.selectPlatformPage(tenantId, status, orderType, offset, size);
        long total = orderMapper.countPlatformPage(tenantId, status, orderType);
        List<OrderVO> items = new ArrayList<>(rows.size());
        for (SubscriptionOrderEntity row : rows) {
            items.add(toVO(row, null));
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        SubscriptionOrderEntity order = orderMapper.selectById(id);
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        // 已支付/已退款的单不能关：钱已经动过，关闭会破坏对账
        if (!BillingConstants.ORDER_CREATED.equals(order.getStatus())
                && !BillingConstants.ORDER_PENDING.equals(order.getStatus())) {
            throw BusinessException.conflict("只有待支付订单可以关闭");
        }
        int rows = orderMapper.closeById(id);
        if (rows == 0) {
            throw BusinessException.conflict("订单状态已变更，请刷新后重试");
        }
        // 券还给客户，额度退回
        couponRedemptionMapper.release(order.getOrderNo());
        if (order.getCouponId() != null) {
            couponMapper.releaseQuota(order.getCouponId());
        }
        Long operatorId = UserContext.get() == null ? null : UserContext.get().getPrincipalId();
        appendEvent(order, "CLOSE", order.getStatus(), BillingConstants.ORDER_CLOSED,
                BillingConstants.OPERATOR_PLATFORM_ADMIN, operatorId, Map.of("reason", "平台关单"));
    }

    @Override
    public BigDecimal refundedAmount(String orderNo) {
        BigDecimal sum = refundOrderMapper.sumRefundedByOrder(orderNo);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    // 计算服务期。抽出来是因为续费/扩席/新购三种口径不同，散在 create 里很容易写串。
    private LocalDate[] resolvePeriod(Long tenantId, String orderType, int months) {
        LocalDate today = LocalDate.now();
        SubscriptionVO current = subscriptionService.current(tenantId);
        boolean hasValidPeriod = current != null && current.getPeriodEnd() != null
                && !current.getPeriodEnd().isBefore(today);

        if (BillingConstants.TYPE_SEAT_EXPAND.equals(orderType) && hasValidPeriod) {
            // 扩席不改变服务期，只在当前周期内增加席位
            LocalDate start = current.getPeriodStart() == null ? today : current.getPeriodStart();
            return new LocalDate[]{start, current.getPeriodEnd()};
        }
        if (hasValidPeriod) {
            // 续费：接着上一期往后延
            LocalDate start = current.getPeriodEnd().plusDays(1);
            return new LocalDate[]{start, start.plusMonths(months).minusDays(1)};
        }
        // 新购或已过期后重新购买
        return new LocalDate[]{today, today.plusMonths(months).minusDays(1)};
    }

    // 券可用性校验：状态、有效期、门槛、适用范围，四条缺一不可
    private CouponEntity requireUsableCoupon(String code, BigDecimal subtotal, String planCode) {
        CouponEntity coupon = couponMapper.selectByCode(code);
        if (coupon == null) {
            throw BusinessException.badRequest("优惠券不存在");
        }
        if (!"ACTIVE".equals(coupon.getStatus())) {
            throw BusinessException.conflict("优惠券已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartTime() != null && now.isBefore(coupon.getStartTime())) {
            throw BusinessException.conflict("优惠券尚未生效");
        }
        if (coupon.getEndTime() != null && now.isAfter(coupon.getEndTime())) {
            throw BusinessException.conflict("优惠券已过期");
        }
        if (coupon.getMinAmount() != null && subtotal.compareTo(coupon.getMinAmount()) < 0) {
            throw BusinessException.conflict("订单金额未达到优惠券使用门槛");
        }
        // applies_to 是 JSON 数组字符串，这里做包含判断即可，不引入额外解析器
        if (coupon.getAppliesTo() != null && !coupon.getAppliesTo().isBlank()
                && !coupon.getAppliesTo().contains(planCode)) {
            throw BusinessException.conflict("该优惠券不适用于当前套餐");
        }
        return coupon;
    }

    // 券抵扣金额：满减取面额，折扣按系数折算并受封顶约束，两者都不超过小计
    private BigDecimal calcCouponAmount(CouponEntity coupon, BigDecimal subtotal) {
        BigDecimal amount;
        if ("AMOUNT".equals(coupon.getCouponType())) {
            amount = nvl(coupon.getDiscountValue());
        } else if ("PERCENT".equals(coupon.getCouponType())) {
            BigDecimal rate = nvl(coupon.getDiscountValue());
            // 折扣系数 0.85 表示打八五折，抵扣 15%
            amount = subtotal.multiply(BigDecimal.ONE.subtract(rate));
            if (coupon.getMaxDiscount() != null && amount.compareTo(coupon.getMaxDiscount()) > 0) {
                amount = coupon.getMaxDiscount();
            }
        } else {
            throw BusinessException.badRequest("未知的优惠券类型：" + coupon.getCouponType());
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(subtotal) > 0) {
            amount = subtotal;
        }
        return amount.max(BigDecimal.ZERO);
    }

    private void appendEvent(SubscriptionOrderEntity order, String type, String from, String to,
                             String operatorType, Long operatorId, Map<String, Object> payload) {
        OrderEventEntity event = new OrderEventEntity();
        event.setId(idGenerator.nextId());
        event.setTenantId(order.getTenantId());
        event.setOrderNo(order.getOrderNo());
        event.setEventType(type);
        event.setFromStatus(from);
        event.setToStatus(to);
        event.setOperatorType(operatorType);
        event.setOperatorId(operatorId);
        event.setPayload(toJson(payload));
        orderEventMapper.insert(event);
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload == null ? new LinkedHashMap<>() : payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("订单事件负载序列化失败", e);
        }
    }

    private OrderVO toVO(SubscriptionOrderEntity entity, BigDecimal refundedAmount) {
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setRefundedAmount(refundedAmount);
        return vo;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
