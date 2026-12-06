package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.SubscriptionStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tenant_subscription")
public class TenantSubscription {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long packageId;
    private Long orderId;
    private SubscriptionStatus status;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer seatLimit;
    private Integer projectLimit;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String packageName;
}
