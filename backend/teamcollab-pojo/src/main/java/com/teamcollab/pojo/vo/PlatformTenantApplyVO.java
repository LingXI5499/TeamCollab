package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 平台开通申请列表项
@Data
public class PlatformTenantApplyVO {

    private Long id;
    private String applyNo;
    private Long tenantId;
    private String teamName;
    private String industry;
    private String ownerName;
    private String ownerEmail;
    private String planCode;
    private Integer seatCount;
    private String source;
    private String status;
    private String rejectReason;
    private LocalDateTime applyTime;
    private LocalDateTime reviewTime;
}
