package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 权限目录新增/修改入参：scope 与 permCode 前缀必须匹配
@Data
public class PermissionSaveRequest {

    @NotBlank(message = "权限码不能为空")
    private String permCode;

    @NotBlank(message = "权限名称不能为空")
    private String permName;

    @NotBlank(message = "归属域不能为空")
    private String scope;

    @NotBlank(message = "权限类型不能为空")
    private String permType;

    @NotBlank(message = "权限分组不能为空")
    private String permGroup;

    // 不传默认启用
    private Integer status;

    private String remark;
}
