package com.teamtask.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.mapper.TaskMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantSubscription;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskOverdueJob {

    private final TaskMapper taskMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final TenantMapper tenantMapper;

    @Scheduled(cron = "0 0 * * * ?")
    public void run() {
        TenantContext.ignore(() -> {
            int overdue = taskMapper.markOverdue();
            List<TenantSubscription> expired = subscriptionMapper.selectList(
                    new LambdaQueryWrapper<TenantSubscription>()
                            .in(TenantSubscription::getStatus, SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)
                            .lt(TenantSubscription::getEndAt, LocalDateTime.now())
            );
            for (TenantSubscription subscription : expired) {
                subscription.setStatus(SubscriptionStatus.EXPIRED);
                subscriptionMapper.updateById(subscription);

                Long active = subscriptionMapper.selectCount(new LambdaQueryWrapper<TenantSubscription>()
                        .eq(TenantSubscription::getTenantId, subscription.getTenantId())
                        .in(TenantSubscription::getStatus, SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)
                        .gt(TenantSubscription::getEndAt, LocalDateTime.now()));
                if (active == null || active == 0) {
                    Tenant tenant = tenantMapper.selectById(subscription.getTenantId());
                    if (tenant != null && tenant.getStatus() != TenantStatus.DISABLED) {
                        tenant.setStatus(TenantStatus.EXPIRED);
                        tenantMapper.updateById(tenant);
                    }
                }
            }
            if (overdue > 0 || !expired.isEmpty()) {
                log.info("定时任务：逾期任务 {} 条，过期订阅 {} 条", overdue, expired.size());
            }
        });
    }
}
