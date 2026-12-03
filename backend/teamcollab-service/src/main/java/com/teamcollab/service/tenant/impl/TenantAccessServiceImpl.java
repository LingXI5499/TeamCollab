package com.teamcollab.service.tenant.impl;

import com.teamcollab.context.TenantContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.mapper.billing.TenantSubscriptionMapper;
import com.teamcollab.mapper.tenant.TenantMapper;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.entity.TenantSubscriptionEntity;
import com.teamcollab.service.tenant.TenantAccessService;
import com.teamcollab.vo.TenantAccessVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 租户访问门槛实现：停用、未购买、已过期三种情况都在这里收口
@Service
public class TenantAccessServiceImpl implements TenantAccessService {

    private final TenantMapper tenantMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final SubscriptionOrderMapper orderMapper;

    public TenantAccessServiceImpl(TenantMapper tenantMapper,
                                   TenantSubscriptionMapper subscriptionMapper,
                                   SubscriptionOrderMapper orderMapper) {
        this.tenantMapper = tenantMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    public TenantAccessVO evaluate(Long tenantId) {
        if (tenantId == null) {
            throw BusinessException.forbidden("当前账号未选择团队");
        }
        TenantEntity tenant = tenantMapper.selectById(tenantId);
        if (tenant == null) {
            throw BusinessException.notFound("团队不存在");
        }

        // selectLatestActive 依赖租户上下文，当前用户查询时可能还没有设置
        TenantSubscriptionEntity subscription = withTenant(tenantId,
                () -> subscriptionMapper.selectLatestActive(tenantId));
        // 访问判定看“已付费最远一期”，页面上展示“当前正在服务的一期”
        TenantSubscriptionEntity current = withTenant(tenantId,
                () -> subscriptionMapper.selectCurrentActive(tenantId));
        TenantSubscriptionEntity display = current != null ? current : subscription;
        SubscriptionOrderEntity pending = withTenant(tenantId,
                () -> orderMapper.selectLatestPendingByTenant(tenantId));

        LocalDate today = LocalDate.now();
        boolean tenantActive = "ACTIVE".equals(tenant.getStatus());
        boolean subscriptionActive = subscription != null
                && "ACTIVE".equals(subscription.getStatus())
                && subscription.getPeriodEnd() != null
                && !subscription.getPeriodEnd().isBefore(today);

        TenantAccessVO vo = new TenantAccessVO();
        vo.setTenantStatus(tenant.getStatus());
        vo.setBillingStatus(tenant.getBillingStatus());
        if (display != null) {
            vo.setPlanCode(display.getPlanCode());
            vo.setSeatLimit(display.getSeatLimit());
            vo.setPeriodStart(display.getPeriodStart());
            vo.setPeriodEnd(display.getPeriodEnd());
            if (display.getPeriodEnd() != null) {
                vo.setDaysToExpire(ChronoUnit.DAYS.between(today, display.getPeriodEnd()));
            }
        }
        if (pending != null) {
            vo.setHasPendingOrder(true);
            vo.setPendingOrderNo(pending.getOrderNo());
        }

        if (!tenantActive) {
            vo.setCanUse(false);
            vo.setReason("TENANT_DISABLED");
            vo.setMessage("团队已停用，请联系平台客服");
            return vo;
        }
        if (subscription == null) {
            vo.setCanUse(false);
            vo.setReason("NO_SUBSCRIPTION");
            vo.setMessage("团队尚未购买套餐，请先完成支付");
            return vo;
        }
        if (!subscriptionActive) {
            vo.setCanUse(false);
            vo.setReason("EXPIRED");
            vo.setMessage("套餐已到期，请续费后继续使用");
            return vo;
        }

        vo.setCanUse(true);
        vo.setReason(null);
        vo.setMessage("套餐有效");
        return vo;
    }

    @Override
    public void requireActive(Long tenantId) {
        TenantAccessVO access = evaluate(tenantId);
        if (!access.isCanUse()) {
            throw BusinessException.forbidden(access.getMessage());
        }
    }

    private <T> T withTenant(Long tenantId, java.util.function.Supplier<T> action) {
        final Object[] result = new Object[1];
        TenantContext.runAs(tenantId, () -> result[0] = action.get());
        @SuppressWarnings("unchecked")
        T value = (T) result[0];
        return value;
    }
}
