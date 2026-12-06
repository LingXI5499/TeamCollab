package com.teamcollab.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 平台客服代建租户入参。MVP 固定 TEAM 套餐、20 席，前端不再选套餐和席位。
@Data
public class PlatformTenantCreateDTO {

    @NotBlank(message = "团队名称不能为空")
    private String tenantName;

    private String industry;

    @NotBlank(message = "所有者姓名不能为空")
    private String ownerName;

    @Email(message = "所有者邮箱格式不正确")
    private String ownerEmail;
}
