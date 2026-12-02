package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 团队角色与已授权限/菜单，供团队角色权限页使用
@Data
public class TenantRoleVO {

    private Long id;

    private String roleCode;

    private String roleName;

    private String roleType;

    private String dataScope;

    private Integer isSystem;

    private Integer status;

    private String remark;

    private Integer permissionCount;

    private Integer memberCount;

    private List<String> permissions = new ArrayList<>();

    private List<Long> menuIds = new ArrayList<>();
}
