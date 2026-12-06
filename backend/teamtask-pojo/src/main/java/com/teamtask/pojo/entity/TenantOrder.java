package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.BillingCycle;
import com.teamtask.common.enums.OrderStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("tenant_order")
public class TenantOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long tenantId;
    private Long packageId;
    private String packageName;
    private BillingCycle billingCycle;
    private BigDecimal amount;
    private OrderStatus status;
    private LocalDateTime paidAt;
    private LocalDateTime activatedAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String tenantName;
}
