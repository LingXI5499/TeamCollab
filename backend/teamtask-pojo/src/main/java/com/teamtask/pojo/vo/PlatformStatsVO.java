package com.teamtask.pojo.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class PlatformStatsVO {
    private long tenantTotal;
    private long trialCount;
    private long activeCount;
    private long expiredCount;
    private long orderCount;
    private BigDecimal revenue;
    private List<Map<String, Object>> packageDistribution;
    private List<Map<String, Object>> recentTenants;
}
