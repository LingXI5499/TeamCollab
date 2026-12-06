package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 登录会话：一次登录一条，用于设备管理与会话跟踪
@Data
@TableName("user_session")
public class UserSessionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String principalType;

    private Long principalId;

    private Long tenantId;

    private String sessionId;

    private String refreshHash;

    private String loginType;

    private String ip;

    private String userAgent;

    private String device;

    private LocalDateTime lastActiveAt;

    private LocalDateTime expiresAt;

    private LocalDateTime revokedAt;

    private String status;

    private LocalDateTime createTime;
}
