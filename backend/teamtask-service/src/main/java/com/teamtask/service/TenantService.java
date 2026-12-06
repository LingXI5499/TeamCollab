package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantPackageMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.TenantProfileRequest;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.pojo.entity.TenantSubscription;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantMapper tenantMapper;
    private final TenantUserMapper tenantUserMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final TenantPackageMapper packageMapper;
    private final ProjectMapper projectMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public Map<String, Object> current() {
        Long tenantId = TenantContext.requireTenantId();
        Tenant tenant = TenantContext.ignore(() -> tenantMapper.selectById(tenantId));
        if (tenant == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        TenantSubscription subscription = subscriptionMapper.selectOne(new LambdaQueryWrapper<TenantSubscription>()
                .eq(TenantSubscription::getTenantId, tenantId)
                .orderByDesc(TenantSubscription::getId)
                .last("LIMIT 1"));
        TenantPackage pkg = subscription == null || subscription.getPackageId() == null
                ? null : packageMapper.selectById(subscription.getPackageId());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("tenant", tenant);
        map.put("subscription", subscription);
        map.put("package", pkg);
        map.put("memberCount", tenantUserMapper.selectCount(null));
        map.put("projectCount", projectMapper.selectCount(null));
        return map;
    }

    public Tenant updateProfile(TenantProfileRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Tenant tenant = tenantGuard.currentTenant();
        if (StringUtils.hasText(request.getName())) {
            tenant.setName(request.getName());
        }
        if (request.getContactName() != null) {
            tenant.setContactName(request.getContactName());
        }
        TenantContext.ignore(() -> tenantMapper.updateById(tenant));
        return tenant;
    }

    public TenantSubscription subscription() {
        return subscriptionMapper.selectOne(new LambdaQueryWrapper<TenantSubscription>()
                .eq(TenantSubscription::getTenantId, TenantContext.requireTenantId())
                .orderByDesc(TenantSubscription::getId)
                .last("LIMIT 1"));
    }
}
