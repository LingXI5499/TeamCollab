package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

// 发送验证码：scene 区分注册/登录/绑定/找回密码
@Data
public class SendVerificationCodeRequest {

    @NotBlank(message = "验证码场景不能为空")
    @Pattern(regexp = "REGISTER|LOGIN|RESET_PASSWORD|BIND_EMAIL|BIND_PHONE",
            message = "验证码场景仅支持 REGISTER/LOGIN/RESET_PASSWORD/BIND_EMAIL/BIND_PHONE")
    private String scene;

    @NotBlank(message = "发送渠道不能为空")
    @Pattern(regexp = "EMAIL|SMS", message = "发送渠道仅支持 EMAIL 或 SMS")
    private String channel;

    @NotBlank(message = "邮箱或手机号不能为空")
    private String target;
}
