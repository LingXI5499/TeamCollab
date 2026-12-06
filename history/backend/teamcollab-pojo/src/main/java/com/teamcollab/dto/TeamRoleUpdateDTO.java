package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 修改团队成员内置身份
@Data
public class TeamRoleUpdateDTO {

    @NotBlank(message = "团队角色不能为空")
    private String teamRole;
}
