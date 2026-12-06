package com.teamcollab.vo;

import lombok.Data;

// 团队详情 + 席位
@Data
public class TeamVO {

    private Long id;
    private String tenantCode;
    private String tenantName;
    private String logoUrl;
    private String industry;
    private String planCode;
    private Integer seatLimit;
    private Integer seatUsed;
    private String status;
    private String ownerName;
}
