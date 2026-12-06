package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 平台项目模板版本，供平台后台维护模板阶段、角色骨架与发布状态
@Data
public class PlatformTemplateVO {

    private Long id;
    private String tmplCode;
    private String tmplName;
    private Integer version;
    private Integer status;
    private String contentJson;
    private String publishStatus;
    private String planScope;
    private String changelog;
    private Integer sourceVersion;
    private LocalDateTime publishedAt;
    private Long publishedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
