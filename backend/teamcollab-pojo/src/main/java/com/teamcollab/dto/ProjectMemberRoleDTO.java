package com.teamcollab.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

// 项目成员角色分配
@Data
public class ProjectMemberRoleDTO {

    @NotEmpty(message = "至少选择一个项目角色")
    private List<String> roles;
}
