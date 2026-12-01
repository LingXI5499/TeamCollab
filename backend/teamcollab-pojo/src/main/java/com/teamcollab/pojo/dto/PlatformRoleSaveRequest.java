package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 平台角色新增/修改入参：roleCode 只在新增时生效，修改后不允许改码
@Data
public class PlatformRoleSaveRequest {

    private String roleCode;

    @NotBlank(message = "角色名称不能为空")
    private String roleName;

    // ALL / TENANT_SERVICE，不传默认 ALL
    private String dataScope;

    private String remark;

    private Integer status;
}
