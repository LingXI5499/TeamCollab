package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 平台角色视图：列表带权限数、账号数，并附当前绑定的权限码与菜单
@Data
public class PlatformRoleVO {

    private Long id;

    private String roleCode;

    private String roleName;

    private Integer isUnique;

    private String dataScope;

    private Integer status;

    private String remark;

    private Integer permissionCount;

    private Integer adminCount;

    private List<String> permissions = new ArrayList<>();

    private List<Long> menuIds = new ArrayList<>();
}
