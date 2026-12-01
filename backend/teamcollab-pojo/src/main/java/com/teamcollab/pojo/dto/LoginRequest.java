package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 登录：租户成员与平台账号共用入口，用 principalType 区分
@Data
public class LoginRequest {

    @NotBlank(message = "账号不能为空")
    private String account;

    @NotBlank(message = "密码不能为空")
    private String password;

    // PASSWORD / EMAIL_CODE / SMS_CODE，当前只实现密码登录
    private String loginType = "PASSWORD";

    // PLATFORM_ADMIN / TENANT_MEMBER，默认租户成员
    private String principalType = "TENANT_MEMBER";

    // 同一用户属于多个团队时，可指定本次登录进入哪个团队
    private Long tenantId;
}
