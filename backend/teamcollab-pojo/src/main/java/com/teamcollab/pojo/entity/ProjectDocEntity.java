package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目协作文档，对应 project_doc；阶段复盘文档也落在这里
@Data
@TableName("project_doc")
public class ProjectDocEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private Long parentId;
    private String title;
    private String contentJson;
    private String contentMd;
    private String contentHtml;
    private String status;
    private Integer versionNo;
    private Long editorId;
    private Integer sortNo;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
