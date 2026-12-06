package com.teamcollab.pojo.vo;

import lombok.Data;

// 项目角色查询行：服务端按 project 分组后转成对外的项目角色列表
@Data
public class ProjectRoleRowVO {

    private Long projectId;

    private String projectName;

    private String roleCode;
}
