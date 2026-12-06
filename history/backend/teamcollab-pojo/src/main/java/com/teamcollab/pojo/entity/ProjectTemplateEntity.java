package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目模板，对应 project_template（平台级表，不参与租户隔离）
@Data
@TableName("project_template")
public class ProjectTemplateEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tmplCode;
    private String tmplName;
    private Integer version;
    private Integer status;
    private String contentJson;
    private String publishStatus;
    private String planScope;
    private String contentHash;
    private Long publishedBy;
    private LocalDateTime publishedAt;
    private String changelog;
    private Integer sourceVersion;
    private String defaultRoleTemplateCode;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
