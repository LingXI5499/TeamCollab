package com.teamcollab.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 平台客服代建租户入参
@Data
public class PlatformTenantCreateDTO {

    @NotBlank(message = "团队名称不能为空")
    private String tenantName;

    private String industry;

    @NotBlank(message = "套餐不能为空")
    private String planCode;

    @NotNull(message = "席位不能为空")
    @Min(value = 1, message = "席位至少 1 个")
    @Max(value = 500, message = "席位最多 500 个")
    private Integer seatLimit;

    @NotBlank(message = "所有者姓名不能为空")
    private String ownerName;

    @Email(message = "所有者邮箱格式不正确")
    private String ownerEmail;
}
