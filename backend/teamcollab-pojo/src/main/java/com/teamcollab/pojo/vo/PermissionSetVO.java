package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.List;
import java.util.Set;

// 权限判定结果：团队角色与项目角色的权限并集，外加版本号
@Data
public class PermissionSetVO {

    private String principalType;

    private List<String> tenantRoles;

    private List<String> projectRoles;

    private Set<String> permissions;

    private String dataScope;

    private long rbacVersion;
}
