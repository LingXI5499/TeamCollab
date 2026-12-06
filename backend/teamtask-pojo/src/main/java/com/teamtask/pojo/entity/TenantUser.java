package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.MemberRole;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tenant_user")
public class TenantUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String username;
    private String passwordHash;
    private String nickname;
    private MemberRole role;
    private Long departmentId;
    private Long positionId;
    private String avatar;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String departmentName;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String positionName;
}
