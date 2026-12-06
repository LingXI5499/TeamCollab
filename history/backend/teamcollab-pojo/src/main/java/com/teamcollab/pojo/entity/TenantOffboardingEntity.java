package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 租户注销申请与数据交付，对应 tenant_offboarding
@Data
@TableName("tenant_offboarding")
public class TenantOffboardingEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String requestNo;

    private String reason;

    // 申请人 tenant_member.id，必须是 OWNER
    private Long applicantId;

    // 审批人 platform_admin.id
    private Long approverId;

    // APPLIED/APPROVED/PACKING/READY/COMPLETED/REJECTED
    private String status;

    private String dataPackageKey;

    private Long packageSize;

    private LocalDateTime packageExpireAt;

    private LocalDateTime scheduledDeleteAt;

    private String rejectReason;

    private LocalDateTime completedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
