package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 成员邀请与激活，对应 tenant_invite
@Data
@TableName("tenant_invite")
public class TenantInviteEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long userId;
    private String email;
    private String userName;
    private String teamRole;
    private String inviteCode;
    private Long inviterId;
    private String source;
    private String status;
    private LocalDateTime expireTime;
    private LocalDateTime acceptedTime;
    private Long acceptMemberId;
    private Long acceptedUserId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
