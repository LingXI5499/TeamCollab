package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 双因子绑定校验：输入认证器上的 6 位动态码
@Data
public class TotpBindRequest {

    @NotBlank(message = "动态验证码不能为空")
    private String code;
}
