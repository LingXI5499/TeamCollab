package com.teamcollab.pojo.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// 平台运营看板聚合结果：租户、收入、订单与初始化漏斗
@Data
public class PlatformDashboardVO {

    private Integer tenantTotal;
    private Integer activeTenants;
    private Integer trialTenants;
    private Integer pendingTenants;
    private Integer paidTenants;

    private Integer seatUsed;
    private Integer seatLimit;

    private BigDecimal mrr;

    private Integer pendingOrders;
    private Integer pendingRefunds;
    private Integer paidOrders;

    private List<PlanSlice> planDistribution = new ArrayList<>();
    private List<LifecycleSlice> lifecycle = new ArrayList<>();
    private List<PlatformTenantVO> recentTenants = new ArrayList<>();

    // 套餐分布：按租户数
    @Data
    public static class PlanSlice {
        private String planCode;
        private String planName;
        private Integer tenantCount;
    }

    // 初始化漏斗：按生命周期阶段
    @Data
    public static class LifecycleSlice {
        private String stage;
        private Integer tenantCount;
    }
}
