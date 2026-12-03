package com.teamcollab.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

// 接受邀请入参：未注册用户通过邀请链接直接设置姓名与密码；
// 已有账号的人先登录，再接受邀请，此时密码可以不填。
@Data
public class InvitationAcceptDTO {

    @Size(max = 64, message = "姓名不能超过 64 个字符")
    private String realName;

    @Size(min = 8, max = 64, message = "密码长度必须为 8-64 个字符")
    private String password;
}
