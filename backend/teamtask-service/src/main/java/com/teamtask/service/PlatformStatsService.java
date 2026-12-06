package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantOrderMapper;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.vo.PlatformStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PlatformStatsService {

    private final TenantMapper tenantMapper;
    private final TenantOrderMapper orderMapper;
    private final PlatformOrderService platformOrderService;

    public PlatformStatsVO stats() {
        PlatformStatsVO vo = new PlatformStatsVO();
        vo.setTenantTotal(tenantMapper.selectCount(null));
        vo.setTrialCount(tenantMapper.selectCount(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getStatus, TenantStatus.TRIAL)));
        vo.setActiveCount(tenantMapper.selectCount(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getStatus, TenantStatus.ACTIVE)));
        vo.setExpiredCount(tenantMapper.selectCount(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getStatus, TenantStatus.EXPIRED)));
        vo.setOrderCount(TenantContext.ignore(() -> orderMapper.selectCount(null)));
        BigDecimal revenue = platformOrderService.revenue();
        vo.setRevenue(revenue == null ? BigDecimal.ZERO : revenue);
        vo.setPackageDistribution(platformOrderService.packageDistribution());
        List<Tenant> recent = tenantMapper.selectList(new LambdaQueryWrapper<Tenant>()
                .orderByDesc(Tenant::getId).last("LIMIT 5"));
        vo.setRecentTenants(recent.stream().map(t -> {
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", t.getId());
            map.put("code", t.getCode());
            map.put("name", t.getName());
            map.put("status", t.getStatus());
            map.put("createdAt", t.getCreatedAt());
            return map;
        }).toList());
        return vo;
    }
}
