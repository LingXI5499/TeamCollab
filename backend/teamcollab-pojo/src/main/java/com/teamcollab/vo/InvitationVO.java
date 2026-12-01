package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 邀请结果
@Data
public class InvitationVO {

    private Long inviteId;
    private String token;
    private String email;
    private String teamRole;
    private LocalDateTime expireTime;
    private String inviteUrl;
}
