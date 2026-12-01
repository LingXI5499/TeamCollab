package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 租户注销申请：只有 OWNER 能提交，原因必填
@Data
public class OffboardingApplyRequest {

    @NotBlank(message = "注销原因不能为空")
    @Size(max = 512, message = "注销原因不能超过 512 个字符")
    private String reason;
}
