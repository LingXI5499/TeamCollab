package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.TenantStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tenant")
public class Tenant {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String contactName;
    private TenantStatus status;
    private LocalDateTime trialStartAt;
    private LocalDateTime trialEndAt;
    private Integer seatLimit;
    private Integer projectLimit;
    private Integer storageLimitMb;
    private Long ownerUserId;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String packageName;
    @TableField(exist = false)
    private LocalDateTime subscriptionEndAt;
    @TableField(exist = false)
    private Long memberCount;
    @TableField(exist = false)
    private Long projectCount;
    @TableField(exist = false)
    private String ownerName;
}
