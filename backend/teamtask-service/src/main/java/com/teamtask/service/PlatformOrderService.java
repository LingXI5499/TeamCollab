package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.OrderStatus;
import com.teamtask.common.enums.RefundStatus;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.RefundRecordMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantOrderMapper;
import com.teamtask.mapper.TenantPackageMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.pojo.dto.RefundAuditRequest;
import com.teamtask.pojo.entity.RefundRecord;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantOrder;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.pojo.entity.TenantSubscription;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlatformOrderService {

    private final TenantOrderMapper orderMapper;
    private final RefundRecordMapper refundMapper;
    private final TenantMapper tenantMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final TenantPackageMapper packageMapper;

    public PageResult<TenantOrder> pageOrders(String keyword, String status, long page, long size) {
        return TenantContext.ignore(() -> {
            Page<TenantOrder> p = new Page<>(page, size);
            LambdaQueryWrapper<TenantOrder> wrapper = new LambdaQueryWrapper<>();
            if (StringUtils.hasText(keyword)) {
                wrapper.and(w -> w.like(TenantOrder::getOrderNo, keyword)
                        .or().like(TenantOrder::getPackageName, keyword));
            }
            if (StringUtils.hasText(status)) {
                wrapper.eq(TenantOrder::getStatus, OrderStatus.valueOf(status));
            }
            wrapper.orderByDesc(TenantOrder::getId);
            orderMapper.selectPage(p, wrapper);
            fillTenantNames(p.getRecords());
            return new PageResult<>(p.getTotal(), p.getRecords());
        });
    }

    public List<RefundRecord> listRefunds(String status) {
        return TenantContext.ignore(() -> {
            LambdaQueryWrapper<RefundRecord> wrapper = new LambdaQueryWrapper<>();
            if (StringUtils.hasText(status)) {
                wrapper.eq(RefundRecord::getStatus, RefundStatus.valueOf(status));
            }
            wrapper.orderByDesc(RefundRecord::getId);
            List<RefundRecord> list = refundMapper.selectList(wrapper);
            for (RefundRecord refund : list) {
                Tenant tenant = tenantMapper.selectById(refund.getTenantId());
                refund.setTenantName(tenant == null ? null : tenant.getName());
            }
            return list;
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public void auditRefund(Long id, RefundAuditRequest request) {
        TenantContext.ignore(() -> {
            RefundRecord refund = refundMapper.selectById(id);
            if (refund == null) {
                throw new BusinessException(ResultCode.NOT_FOUND);
            }
            if (refund.getStatus() != RefundStatus.PENDING) {
                throw new BusinessException(ResultCode.STATUS_INVALID);
            }
            refund.setAuditUserId(UserContext.userId());
            refund.setAuditRemark(request.getRemark());
            if (Boolean.TRUE.equals(request.getApproved())) {
                refund.setStatus(RefundStatus.REFUNDED);
                refund.setRefundedAt(LocalDateTime.now());
                refundMapper.updateById(refund);

                TenantOrder order = orderMapper.selectById(refund.getOrderId());
                if (order != null) {
                    order.setStatus(OrderStatus.REFUNDED);
                    orderMapper.updateById(order);
                }

                TenantSubscription subscription = subscriptionMapper.selectOne(
                        new LambdaQueryWrapper<TenantSubscription>()
                                .eq(TenantSubscription::getTenantId, refund.getTenantId())
                                .eq(TenantSubscription::getStatus, SubscriptionStatus.ACTIVE)
                                .orderByDesc(TenantSubscription::getId)
                                .last("LIMIT 1"));
                if (subscription != null) {
                    subscription.setStatus(SubscriptionStatus.CANCELLED);
                    subscriptionMapper.updateById(subscription);
                }
                Long active = subscriptionMapper.selectCount(new LambdaQueryWrapper<TenantSubscription>()
                        .eq(TenantSubscription::getTenantId, refund.getTenantId())
                        .in(TenantSubscription::getStatus, SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)
                        .gt(TenantSubscription::getEndAt, LocalDateTime.now()));
                if (active == null || active == 0) {
                    Tenant tenant = tenantMapper.selectById(refund.getTenantId());
                    if (tenant != null) {
                        tenant.setStatus(TenantStatus.EXPIRED);
                        tenantMapper.updateById(tenant);
                    }
                }
            } else {
                refund.setStatus(RefundStatus.REJECTED);
                refundMapper.updateById(refund);

                TenantOrder order = orderMapper.selectById(refund.getOrderId());
                if (order != null && order.getStatus() == OrderStatus.REFUNDING) {
                    order.setStatus(OrderStatus.ACTIVE);
                    orderMapper.updateById(order);
                }
            }
        });
    }

    public BigDecimal revenue() {
        return TenantContext.ignore(() -> {
            List<Map<String, Object>> rows = orderMapper.selectMaps(new QueryWrapper<TenantOrder>()
                    .select("COALESCE(SUM(amount), 0) AS total")
                    .in("status", List.of(OrderStatus.PAID.name(), OrderStatus.ACTIVE.name())));
            if (rows == null || rows.isEmpty()) {
                return BigDecimal.ZERO;
            }
            Object total = rows.get(0).get("total");
            return total == null ? BigDecimal.ZERO : new BigDecimal(total.toString());
        });
    }

    public List<Map<String, Object>> packageDistribution() {
        return TenantContext.ignore(() -> {
            List<Map<String, Object>> rows = subscriptionMapper.selectMaps(new QueryWrapper<TenantSubscription>()
                    .select("package_id AS packageId", "COUNT(*) AS count")
                    .in("status", List.of(SubscriptionStatus.TRIAL.name(), SubscriptionStatus.ACTIVE.name()))
                    .groupBy("package_id"));
            Map<Long, String> packageNames = packageMapper.selectList(null).stream()
                    .collect(Collectors.toMap(TenantPackage::getId, TenantPackage::getName));
            for (Map<String, Object> row : rows) {
                Object packageId = row.get("packageId");
                Long id = packageId == null ? null : Long.valueOf(packageId.toString());
                row.put("packageName", id == null ? "未绑定套餐" : packageNames.getOrDefault(id, "未知套餐"));
            }
            return rows;
        });
    }

    private void fillTenantNames(Collection<TenantOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        List<Long> tenantIds = orders.stream().map(TenantOrder::getTenantId).distinct().toList();
        Map<Long, Tenant> tenants = tenantMapper.selectBatchIds(tenantIds).stream()
                .collect(Collectors.toMap(Tenant::getId, Function.identity()));
        orders.forEach(order -> {
            Tenant tenant = tenants.get(order.getTenantId());
            order.setTenantName(tenant == null ? null : tenant.getName());
        });
    }
}
