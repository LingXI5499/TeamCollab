package com.teamcollab.pojo.dto;

import lombok.Data;

import java.util.List;

// 覆盖式绑定平台角色权限：传空数组表示清空
@Data
public class RolePermissionAssignRequest {

    private List<String> permissions;

    // 前端带上的版本号，仅用于日志与冲突提示，本期不做强校验
    private Long version;
}
