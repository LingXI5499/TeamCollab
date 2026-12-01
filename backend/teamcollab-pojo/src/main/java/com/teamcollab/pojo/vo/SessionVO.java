package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 我的登录会话，current 标记请求所在的会话
@Data
public class SessionVO {

    private String sessionId;

    private Long tenantId;

    private String loginType;

    private String ip;

    private String userAgent;

    private String device;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;

    private String status;

    private boolean current;
}
