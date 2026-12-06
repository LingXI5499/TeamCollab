package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.BillingCycle;
import com.teamtask.common.enums.OrderStatus;
import com.teamtask.common.enums.RefundStatus;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.PaymentRecordMapper;
import com.teamtask.mapper.RefundRecordMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantOrderMapper;
import com.teamtask.mapper.TenantPackageMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.pojo.dto.OrderCreateRequest;
import com.teamtask.pojo.dto.RefundCreateRequest;
import com.teamtask.pojo.entity.PaymentRecord;
import com.teamtask.pojo.entity.RefundRecord;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantOrder;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.pojo.entity.TenantSubscription;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final TenantPackageMapper packageMapper;
    private final TenantOrderMapper orderMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final PaymentRecordMapper paymentMapper;
    private final RefundRecordMapper refundMapper;
    private final TenantMapper tenantMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<TenantPackage> packages() {
        return packageMapper.selectList(new LambdaQueryWrapper<TenantPackage>()
                .eq(TenantPackage::getStatus, 1)
                .orderByAsc(TenantPackage::getSort));
    }

    public TenantSubscription subscription() {
        TenantSubscription subscription = subscriptionMapper.selectOne(new LambdaQueryWrapper<TenantSubscription>()
                .eq(TenantSubscription::getTenantId, TenantContext.requireTenantId())
                .orderByDesc(TenantSubscription::getId)
                .last("LIMIT 1"));
        if (subscription != null && subscription.getPackageId() != null) {
            TenantPackage pkg = packageMapper.selectById(subscription.getPackageId());
            subscription.setPackageName(pkg == null ? null : pkg.getName());
        }
        return subscription;
    }

    public List<TenantOrder> orders() {
        return orderMapper.selectList(new LambdaQueryWrapper<TenantOrder>()
                .orderByDesc(TenantOrder::getId));
    }

    public List<RefundRecord> refunds() {
        return refundMapper.selectList(new LambdaQueryWrapper<RefundRecord>()
                .orderByDesc(RefundRecord::getId));
    }

    public TenantOrder createOrder(OrderCreateRequest request) {
        permissionService.requireTenantAdmin();
        TenantPackage pkg = packageMapper.selectById(request.getPackageId());
        if (pkg == null || pkg.getStatus() == null || pkg.getStatus() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND, "套餐不存在或已停用");
        }
        TenantOrder order = new TenantOrder();
        order.setOrderNo(nextNo("SO"));
        order.setTenantId(TenantContext.requireTenantId());
        order.setPackageId(pkg.getId());
        order.setPackageName(pkg.getName());
        order.setBillingCycle(request.getBillingCycle());
        order.setAmount(request.getBillingCycle() == BillingCycle.YEAR
                ? pkg.getPriceYear() : pkg.getPriceMonth());
        order.setStatus(OrderStatus.CREATED);
        orderMapper.insert(order);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public TenantOrder pay(Long orderId) {
        permissionService.requireTenantAdmin();
        TenantOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new BusinessException(ResultCode.STATUS_INVALID);
        }
        TenantPackage pkg = packageMapper.selectById(order.getPackageId());
        if (pkg == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "套餐不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(now);
        orderMapper.updateById(order);

        PaymentRecord payment = new PaymentRecord();
        payment.setOrderId(order.getId());
        payment.setOrderNo(order.getOrderNo());
        payment.setTenantId(order.getTenantId());
        payment.setChannel("MOCK");
        payment.setAmount(order.getAmount());
        payment.setTransactionNo("MOCK-" + order.getOrderNo());
        payment.setStatus("SUCCESS");
        payment.setPaidAt(now);
        payment.setRawPayload("{\"channel\":\"MOCK\",\"result\":\"SUCCESS\"}");
        paymentMapper.insert(payment);

        activateSubscription(order, pkg, now);
        order.setStatus(OrderStatus.ACTIVE);
        order.setActivatedAt(now);
        orderMapper.updateById(order);
        return order;
    }

    public RefundRecord createRefund(RefundCreateRequest request) {
        permissionService.requireTenantAdmin();
        TenantOrder order = orderMapper.selectById(request.getOrderId());
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.ACTIVE) {
            throw new BusinessException(ResultCode.STATUS_INVALID);
        }
        RefundRecord refund = new RefundRecord();
        refund.setRefundNo(nextNo("RF"));
        refund.setOrderId(order.getId());
        refund.setOrderNo(order.getOrderNo());
        refund.setTenantId(order.getTenantId());
        refund.setAmount(order.getAmount());
        refund.setReason(request.getReason());
        refund.setStatus(RefundStatus.PENDING);
        refund.setApplyUserId(com.teamtask.common.context.UserContext.userId());
        refundMapper.insert(refund);

        order.setStatus(OrderStatus.REFUNDING);
        orderMapper.updateById(order);
        return refund;
    }

    private void activateSubscription(TenantOrder order, TenantPackage pkg, LocalDateTime now) {
        TenantSubscription existing = subscriptionMapper.selectOne(new LambdaQueryWrapper<TenantSubscription>()
                .eq(TenantSubscription::getTenantId, order.getTenantId())
                .eq(TenantSubscription::getStatus, SubscriptionStatus.ACTIVE)
                .orderByDesc(TenantSubscription::getId)
                .last("LIMIT 1"));
        LocalDateTime start = now;
        if (existing != null && existing.getEndAt() != null && existing.getEndAt().isAfter(now)) {
            start = existing.getEndAt();
        }
        LocalDateTime end = order.getBillingCycle() == BillingCycle.YEAR
                ? start.plusYears(1) : start.plusMonths(1);

        TenantSubscription subscription;
        if (existing != null) {
            subscription = existing;
            subscription.setPackageId(pkg.getId());
            subscription.setOrderId(order.getId());
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setStartAt(existing.getStartAt());
            subscription.setEndAt(end);
            subscription.setSeatLimit(pkg.getSeatLimit());
            subscription.setProjectLimit(pkg.getProjectLimit());
            subscriptionMapper.updateById(subscription);
        } else {
            subscription = new TenantSubscription();
            subscription.setTenantId(order.getTenantId());
            subscription.setPackageId(pkg.getId());
            subscription.setOrderId(order.getId());
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setStartAt(now);
            subscription.setEndAt(end);
            subscription.setSeatLimit(pkg.getSeatLimit());
            subscription.setProjectLimit(pkg.getProjectLimit());
            subscriptionMapper.insert(subscription);
        }

        Tenant tenant = TenantContext.ignore(() -> tenantMapper.selectById(order.getTenantId()));
        if (tenant != null) {
            tenant.setStatus(TenantStatus.ACTIVE);
            tenant.setSeatLimit(pkg.getSeatLimit());
            tenant.setProjectLimit(pkg.getProjectLimit());
            tenant.setStorageLimitMb(pkg.getStorageLimitMb());
            TenantContext.ignore(() -> tenantMapper.updateById(tenant));
        }
    }

    private String nextNo(String prefix) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(1000, 9999);
        return prefix + time + random;
    }
}
