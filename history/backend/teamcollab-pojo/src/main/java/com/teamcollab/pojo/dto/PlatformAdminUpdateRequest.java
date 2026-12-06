package com.teamcollab.pojo.dto;

import lombok.Data;

// 修改平台账号资料：登录名与密码不在本接口调整
@Data
public class PlatformAdminUpdateRequest {

    private String realName;

    private String email;

    private String phone;
}
