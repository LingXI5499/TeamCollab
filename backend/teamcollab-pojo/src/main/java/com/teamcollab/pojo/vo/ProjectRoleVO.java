package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.List;

// 当前用户在某个项目下的角色
@Data
public class ProjectRoleVO {

    private Long projectId;

    private String projectName;

    private List<String> roles;
}
