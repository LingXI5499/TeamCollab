package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

// 新建平台账号：只能绑定客服角色，不能直接创建超管
@Data
public class PlatformAdminCreateRequest {

    @NotBlank(message = "登录名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    @NotBlank(message = "姓名不能为空")
    private String realName;

    private String email;

    private String phone;

    // 不传默认绑定 PLATFORM_SUPPORT
    private List<String> roleCodes;
}
