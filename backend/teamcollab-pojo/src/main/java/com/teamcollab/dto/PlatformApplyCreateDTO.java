package com.teamcollab.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 平台模拟自助申请入参（用于联调与客服代录）
@Data
public class PlatformApplyCreateDTO {

    @NotBlank(message = "团队名称不能为空")
    private String teamName;

    private String industry;

    @NotBlank(message = "申请人不能为空")
    private String ownerName;

    @NotBlank(message = "申请人邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String ownerEmail;

    @NotBlank(message = "套餐不能为空")
    private String planCode;

    @NotNull(message = "席位不能为空")
    @Min(value = 1, message = "席位至少 1 个")
    @Max(value = 10, message = "自助申请最多 10 席，超过请走客服代建")
    private Integer seatCount;
}
