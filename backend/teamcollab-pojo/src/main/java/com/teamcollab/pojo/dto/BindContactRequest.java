package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 绑定或更换邮箱/手机号：目标二选一，需带对应场景的验证码
@Data
public class BindContactRequest {

    private String email;

    private String phone;

    @NotBlank(message = "验证码不能为空")
    private String code;
}
