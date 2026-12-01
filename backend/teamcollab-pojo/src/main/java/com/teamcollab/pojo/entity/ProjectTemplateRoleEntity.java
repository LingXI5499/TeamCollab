package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目模板预置角色清单，对应 project_template_role
@Data
@TableName("project_template_role")
public class ProjectTemplateRoleEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;
    private String roleCode;
    private String roleName;
    private String remark;
    private LocalDateTime createTime;
}
