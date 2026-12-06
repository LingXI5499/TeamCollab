package com.teamtask.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TenantCreateRequest {
    @NotBlank(message = "租户编码不能为空")
    private String code;
    @NotBlank(message = "企业名称不能为空")
    private String name;
    private String contactName;
    @NotBlank(message = "所有者用户名不能为空")
    private String ownerUsername;
    private String ownerNickname;
    @NotBlank(message = "所有者初始密码不能为空")
    private String ownerPassword;
    private String remark;
}
