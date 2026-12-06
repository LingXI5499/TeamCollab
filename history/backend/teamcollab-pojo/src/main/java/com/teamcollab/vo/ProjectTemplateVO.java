package com.teamcollab.vo;

import lombok.Data;

// 可用项目模板
@Data
public class ProjectTemplateVO {

    private Long id;
    private String tmplCode;
    private String tmplName;
    private Integer version;
    private String contentJson;
    private String planScope;
}
