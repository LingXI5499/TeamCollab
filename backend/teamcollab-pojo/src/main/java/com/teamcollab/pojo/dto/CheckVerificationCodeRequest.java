package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

// 校验验证码：只校验，不消费；真正消费发生在注册/绑定动作里
@Data
public class CheckVerificationCodeRequest {

    @NotBlank(message = "验证码场景不能为空")
    private String scene;

    @NotBlank(message = "邮箱或手机号不能为空")
    private String target;

    @NotBlank(message = "验证码不能为空")
    @Pattern(regexp = "\\d{6}", message = "验证码必须是 6 位数字")
    private String code;
}
