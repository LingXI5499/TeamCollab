package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 团队即租户，对应 tenant
@Data
@TableName("tenant")
public class TenantEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String tenantCode;

    private String tenantName;

    private String logoUrl;

    private String industry;

    private String planCode;

    private Integer seatLimit;

    private Integer seatUsed;

    private String ownerName;

    private String ownerEmail;

    private String ownerPhone;

    private String status;

    private String billingStatus;

    private String lifecycleStage;

    private LocalDate trialEnd;

    private LocalDate renewDate;

    private LocalDateTime activatedAt;

    private LocalDateTime initializedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
