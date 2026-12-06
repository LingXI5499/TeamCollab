package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 平台拒绝开通申请入参
@Data
public class PlatformApplyRejectDTO {

    @NotBlank(message = "拒绝原因不能为空")
    private String reason;
}
