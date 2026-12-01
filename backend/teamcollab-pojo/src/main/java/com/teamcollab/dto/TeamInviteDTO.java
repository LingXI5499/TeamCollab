package com.teamcollab.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 邀请成员入参
@Data
public class TeamInviteDTO {

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    private String name;

    // 预授内置身份，默认 MEMBER
    private String teamRole;
}
