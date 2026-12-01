package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

// 批量权限校验：按钮级控制用，一次请求返回 permission -> boolean
@Data
public class PermissionCheckRequest {

    @NotEmpty(message = "待校验的权限码不能为空")
    private List<String> permissions;

    private Long projectId;
}
