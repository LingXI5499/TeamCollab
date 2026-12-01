package com.teamcollab.vo;

import lombok.Data;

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
}
