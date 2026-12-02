package com.teamcollab.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 项目角色
@Data
public class ProjectRoleVO {

    private Long id;
    private String roleCode;
    private String roleName;
    private String roleType;
    private String dataScope;
    private Integer permCount;
    private Integer memberCount;
    // 角色配置页使用：已授权限码与菜单 ID
    private List<String> permissions = new ArrayList<>();
    private List<Long> menuIds = new ArrayList<>();
}
