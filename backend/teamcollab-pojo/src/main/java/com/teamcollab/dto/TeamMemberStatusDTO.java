package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

// 团队成员启停：MVP 只允许 ACTIVE / DISABLED，OWNER 不允许被停用
@Data
public class TeamMemberStatusDTO {

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "ACTIVE|DISABLED", message = "状态只支持 ACTIVE / DISABLED")
    private String status;
}
