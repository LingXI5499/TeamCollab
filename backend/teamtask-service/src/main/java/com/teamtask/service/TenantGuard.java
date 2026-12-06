package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantSubscription;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class TenantGuard {

    private final TenantMapper tenantMapper;
    private final TenantSubscriptionMapper subscriptionMapper;

    public Tenant currentTenant() {
        Long tenantId = TenantContext.requireTenantId();
        return TenantContext.ignore(() -> tenantMapper.selectById(tenantId));
    }

    public void requireWritable() {
        Tenant tenant = currentTenant();
        if (tenant == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "租户不存在");
        }
        if (tenant.getStatus() == TenantStatus.DISABLED) {
            throw new BusinessException(ResultCode.TENANT_DISABLED);
        }
        if (tenant.getStatus() == TenantStatus.EXPIRED) {
            throw new BusinessException(ResultCode.TRIAL_EXPIRED);
        }
        if (tenant.getStatus() == TenantStatus.TRIAL
                && tenant.getTrialEndAt() != null
                && tenant.getTrialEndAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.TRIAL_EXPIRED);
        }
        if (tenant.getStatus() == TenantStatus.ACTIVE) {
            Long active = subscriptionMapper.selectCount(new LambdaQueryWrapper<TenantSubscription>()
                    .eq(TenantSubscription::getTenantId, tenant.getId())
                    .eq(TenantSubscription::getStatus, SubscriptionStatus.ACTIVE)
                    .gt(TenantSubscription::getEndAt, LocalDateTime.now()));
            if (active == null || active == 0) {
                throw new BusinessException(ResultCode.TRIAL_EXPIRED);
            }
        }
    }
}
