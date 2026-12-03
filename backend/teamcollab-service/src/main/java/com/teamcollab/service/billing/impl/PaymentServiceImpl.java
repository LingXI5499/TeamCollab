package com.teamcollab.service.billing.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.dto.PaymentNotifyDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.CouponRedemptionMapper;
import com.teamcollab.mapper.billing.OrderEventMapper;
import com.teamcollab.mapper.billing.PaymentNotifyMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.pojo.entity.OrderEventEntity;
import com.teamcollab.pojo.entity.PaymentNotifyEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.DunningService;
import com.teamcollab.service.billing.PaymentChannelGateway;
import com.teamcollab.service.billing.PaymentService;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.PaymentNotifyResultVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

// 支付回调服务实现。
// 幂等三层：
//   1) payment_notify 的 uk_channel_trade(channel, trade_no) 唯一键——重复回调插入直接失败
//   2) markPaid 带 status IN ('CREATED','PENDING') 条件——重复结算影响 0 行
//   3) 权益快照 append-only——即使前两层都被绕过，也不会出现两份权益
// 验签失败的报文<b>不写 payment_notify</b>：那张表的唯一键是幂等键，
// 写进去会把真实回调挡在门外（伪造报文就能让真回调永远失败）。
@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final SubscriptionOrderMapper orderMapper;
    private final PaymentNotifyMapper notifyMapper;
    private final CouponRedemptionMapper couponRedemptionMapper;
    private final OrderEventMapper orderEventMapper;
    private final SubscriptionService subscriptionService;
    private final DunningService dunningService;
    private final PaymentChannelGateway gateway;
    private final OutboxService outboxService;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public PaymentServiceImpl(SubscriptionOrderMapper orderMapper,
                              PaymentNotifyMapper notifyMapper,
                              CouponRedemptionMapper couponRedemptionMapper,
                              OrderEventMapper orderEventMapper,
                              SubscriptionService subscriptionService,
                              DunningService dunningService,
                              PaymentChannelGateway gateway,
                              OutboxService outboxService,
                              IdGenerator idGenerator,
                              ObjectMapper objectMapper) {
        this.orderMapper = orderMapper;
        this.notifyMapper = notifyMapper;
        this.couponRedemptionMapper = couponRedemptionMapper;
        this.orderEventMapper = orderEventMapper;
        this.subscriptionService = subscriptionService;
        this.dunningService = dunningService;
        this.gateway = gateway;
        this.outboxService = outboxService;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentNotifyResultVO handleNotify(PaymentNotifyDTO dto) {
        // 1) 验签：不过直接拒，不写流水（避免污染幂等键）
        boolean verified = gateway.verifyNotify(dto.getChannel(), dto.getOrderNo(), dto.getTradeNo(),
                dto.getAmount(), dto.getTimestamp(), dto.getSign());
        if (!verified) {
            log.warn("支付回调验签失败，已丢弃 orderNo={} tradeNo={}", dto.getOrderNo(), dto.getTradeNo());
            return result(false, "验签失败", false, dto.getOrderNo(), null);
        }

        // 2) 幂等第一层：唯一键插入
        PaymentNotifyEntity notify = new PaymentNotifyEntity();
        notify.setId(idGenerator.nextId());
        notify.setOrderNo(dto.getOrderNo());
        notify.setChannel(dto.getChannel());
        notify.setTradeNo(dto.getTradeNo());
        notify.setAmount(dto.getAmount());
        notify.setCurrency(dto.getCurrency() == null ? "CNY" : dto.getCurrency());
        notify.setRawBody(truncate(toJson(dto), 2000));
        notify.setVerifyPass(1);
        notify.setProcessed(0);
        try {
            notifyMapper.insert(notify);
        } catch (DuplicateKeyException e) {
            // 已经收过同一笔流水：回 success，否则渠道会一直重推
            log.info("重复支付回调已忽略 orderNo={} tradeNo={}", dto.getOrderNo(), dto.getTradeNo());
            return result(true, "重复回调已忽略", false, dto.getOrderNo(), null);
        }

        // 3) 定位订单（回调没有租户上下文，先跨租户查，再切到该租户处理）
        SubscriptionOrderEntity order = orderMapper.selectByOrderNoAcrossTenant(dto.getOrderNo());
        if (order == null) {
            notifyMapper.markProcessed(notify.getId(), "订单不存在");
            return result(false, "订单不存在", false, dto.getOrderNo(), null);
        }

        // 4) 金额核对：回调金额必须等于订单应付，防止改价报文
        BigDecimal payable = order.getPayableAmount() == null ? BigDecimal.ZERO : order.getPayableAmount();
        if (dto.getAmount() == null || dto.getAmount().compareTo(payable) != 0) {
            notifyMapper.markProcessed(notify.getId(), "回调金额与订单应付不一致");
            log.warn("回调金额不一致 orderNo={} notify={} payable={}",
                    dto.getOrderNo(), dto.getAmount(), payable);
            return result(false, "金额不一致", false, dto.getOrderNo(), payable);
        }

        // 5) 非成功状态只留痕，不记账
        if (!"SUCCESS".equalsIgnoreCase(dto.getStatus())) {
            notifyMapper.markProcessed(notify.getId(), "非成功状态：" + dto.getStatus());
            return result(true, "非成功状态已记录", false, dto.getOrderNo(), payable);
        }

        // 6) 结算：整个授予过程在租户上下文内完成，让租户拦截器正常工作
        final boolean[] firstProcessed = {false};
        TenantContext.runAs(order.getTenantId(), () ->
                firstProcessed[0] = settle(order, dto.getChannel(), dto.getTradeNo()));

        notifyMapper.markProcessed(notify.getId(), null);
        return result(true, firstProcessed[0] ? "处理成功" : "订单已结算，忽略重复回调",
                firstProcessed[0], dto.getOrderNo(), payable);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settleFreeOrder(String orderNo) {
        SubscriptionOrderEntity order = orderMapper.selectByOrderNoAcrossTenant(orderNo);
        if (order == null) {
            log.warn("0 元单结算时订单不存在 orderNo={}", orderNo);
            return;
        }
        final boolean[] settled = {false};
        String tradeNo = "FREE-" + orderNo;
        TenantContext.runAs(order.getTenantId(), () -> settled[0] = settle(order, "FREE", tradeNo));
        if (!settled[0]) {
            log.info("0 元单无需重复结算 orderNo={}", orderNo);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void mockPay(String orderNo) {
        Long tenantId = UserContext.tenantId();
        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(orderNo);
        if (order == null || !tenantId.equals(order.getTenantId())) {
            throw BusinessException.notFound("订单不存在");
        }
        if (BillingConstants.ORDER_PAID.equals(order.getStatus())
                || BillingConstants.ORDER_EFFECTIVE.equals(order.getStatus())) {
            return;
        }
        if (!BillingConstants.ORDER_PENDING.equals(order.getStatus())) {
            throw BusinessException.conflict("当前订单状态不可支付");
        }
        final boolean[] settled = {false};
        TenantContext.runAs(tenantId, () -> settled[0] = settle(order, "MOCK", "MOCK-" + orderNo));
        if (!settled[0]) {
            throw BusinessException.conflict("订单已支付或状态已变化，请刷新后查看");
        }
    }

    // 真正的记账：订单状态 → 券核销 → 权益快照 → 事件 → outbox 通知
    // 返回 false 表示这笔单已经结算过（并发回调的后者会走到这里）
    private boolean settle(SubscriptionOrderEntity order, String channel, String tradeNo) {
        LocalDateTime now = LocalDateTime.now();
        int updated = orderMapper.markPaid(order.getOrderNo(), channel, tradeNo, now,
                order.getPeriodStart(), order.getPeriodEnd());
        if (updated == 0) {
            // 另一个回调已经结算过：不再重复授予权益
            return false;
        }

        // 券从"锁定"转"已用"
        couponRedemptionMapper.markUsed(order.getOrderNo());

        // 授予权益：按订单快照的 plan_version 生成新的 ACTIVE 快照
        subscriptionService.grantForOrder(order);
        orderMapper.updateGrantStatus(order.getOrderNo(), BillingConstants.GRANT_GRANTED);
        orderMapper.updateStatus(order.getOrderNo(), BillingConstants.ORDER_PAID, BillingConstants.ORDER_EFFECTIVE);

        appendEvent(order, "PAY_SUCCESS", BillingConstants.ORDER_PENDING, BillingConstants.ORDER_PAID,
                BillingConstants.OPERATOR_CHANNEL, null, Map.of("tradeNo", tradeNo, "channel", channel));
        appendEvent(order, "GRANT", BillingConstants.ORDER_PAID, BillingConstants.ORDER_PAID,
                BillingConstants.OPERATOR_SYSTEM, null, Map.of("planVersion", order.getPlanVersion()));
        appendEvent(order, "EFFECTIVE", BillingConstants.ORDER_PAID, BillingConstants.ORDER_EFFECTIVE,
                BillingConstants.OPERATOR_SYSTEM, null, Map.of("periodEnd", String.valueOf(order.getPeriodEnd())));

        // 通知走 outbox：与业务同事务，投递由 OutboxRelayJob 负责
        publishPaidNotification(order);
        // 续费提醒链：到期前 T7/T3/T1 与逾期 O1/O7，客户付款后整条链置 DONE
        dunningService.createTasksForOrder(order);
        return true;
    }

    // 支付成功通知：只说"发哪个模板、给谁、变量是什么"，文案在模板表里
    private void publishPaidNotification(SubscriptionOrderEntity order) {
        NotificationDispatchDTO dispatch = new NotificationDispatchDTO();
        dispatch.setTenantId(order.getTenantId());
        dispatch.setTemplateCode("ORDER_PAID");
        dispatch.setScene(BillingConstants.SCENE_BILLING);
        dispatch.setReceivers("TENANT_ADMIN");
        dispatch.setBizType("ORDER");
        dispatch.setBizNo(order.getOrderNo());
        dispatch.setLinkUrl("/billing/orders/" + order.getOrderNo());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("orderNo", order.getOrderNo());
        variables.put("amount", order.getPayableAmount() == null ? "0.00" : order.getPayableAmount().toPlainString());
        variables.put("planCode", order.getPlanCode());
        variables.put("periodEnd", String.valueOf(order.getPeriodEnd()));
        dispatch.setVariables(variables);

        outboxService.append("ORDER", order.getOrderNo(), "ORDER_PAID",
                "billing.notification.order_paid", toMap(dispatch));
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

    private PaymentNotifyResultVO result(boolean success, String message, boolean firstProcessed,
                                         String orderNo, BigDecimal payable) {
        PaymentNotifyResultVO vo = new PaymentNotifyResultVO();
        vo.setSuccess(success);
        vo.setMessage(message);
        vo.setFirstProcessed(firstProcessed);
        vo.setOrderNo(orderNo);
        vo.setPayableAmount(payable);
        return vo;
    }

    // 派发指令转 Map，交给 outbox 序列化
    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(NotificationDispatchDTO dispatch) {
        return objectMapper.convertValue(dispatch, Map.class);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("支付回调报文序列化失败", e);
        }
    }

    // 原始报文只留前 2000 字符：够排障，又不至于把一张表撑爆
    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
