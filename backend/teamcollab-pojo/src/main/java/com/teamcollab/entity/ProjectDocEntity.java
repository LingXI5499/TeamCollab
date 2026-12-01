package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目协作文档。对应 project_doc。
// content_json（块结构）是唯一真相，content_md / content_html 都是派生、可重建。
// 只有"发布"才写 project_doc_version，草稿保存只更新本表，避免版本膨胀。
@Data
@TableName("project_doc")
public class ProjectDocEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long projectId;

    // 父页面，0 为根
    private Long parentId;

    private String title;

    // 块结构（ProseMirror/Tiptap），协同编辑的唯一真相
    private String contentJson;

    // 纯文本派生：供检索、导出与版本 diff
    private String contentMd;

    // 渲染后的 HTML 缓存
    private String contentHtml;

    // DRAFT / PUBLISHED / ARCHIVED
    private String status;

    private Integer versionNo;

    private Long editorId;

    private Integer sortNo;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer isDeleted;
}
