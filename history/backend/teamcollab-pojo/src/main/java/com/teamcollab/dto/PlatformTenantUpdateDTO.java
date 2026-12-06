package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 平台客服编辑租户基础信息；套餐与席位固定，不接受修改
@Data
public class PlatformTenantUpdateDTO {

    @NotBlank(message = "团队名称不能为空")
    @Size(max = 64, message = "团队名称不能超过 64 字")
    private String tenantName;

    @Size(max = 32, message = "行业不能超过 32 字")
    private String industry;

    @NotBlank(message = "所有者姓名不能为空")
    @Size(max = 64, message = "所有者姓名不能超过 64 字")
    private String ownerName;

    private String ownerEmail;
}
