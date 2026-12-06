package com.teamcollab.pojo.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 平台租户列表项：只暴露运营元数据，不读团队业务内容
@Data
public class PlatformTenantVO {

    private Long id;
    private String tenantCode;
    private String tenantName;
    private String industry;
    private String planCode;
    private String planName;
    private Integer seatLimit;
    private Integer seatUsed;
    private String ownerName;
    private String ownerEmail;
    private String status;
    private String billingStatus;
    private String lifecycleStage;
    private LocalDate trialEnd;
    private LocalDate renewDate;
    private BigDecimal mrr;
    private LocalDateTime activatedAt;
    private LocalDateTime initializedAt;
    private LocalDateTime firstProjectAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
