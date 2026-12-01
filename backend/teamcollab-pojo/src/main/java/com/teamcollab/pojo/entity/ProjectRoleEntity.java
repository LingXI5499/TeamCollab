package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目角色，对应 project_role
@Data
@TableName("project_role")
public class ProjectRoleEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private String roleCode;
    private String roleName;
    private String roleType;
    private String dataScope;
    private Long sourceRoleTemplateId;
    private String sourceRoleCode;
    private Integer templateVersion;
    private Integer isCustomized;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
