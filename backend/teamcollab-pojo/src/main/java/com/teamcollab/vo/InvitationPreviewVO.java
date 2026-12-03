package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 邀请预览：不登录也能看到要加入哪个团队、用什么邮箱、什么身份。
// 不返回邀请人手机号等敏感信息，只返回展示所需字段。
@Data
public class InvitationPreviewVO {

    private Long tenantId;
    private String tenantName;
    private String email;
    private String userName;
    private String teamRole;
    private String status;
    private LocalDateTime expireTime;
    // 该邮箱是否已有账号：有账号必须先登录，不能匿名重置密码
    private Boolean accountExists;
    // 邀请当前是否可用（状态 PENDING 且未过期）
    private Boolean valid;
}
