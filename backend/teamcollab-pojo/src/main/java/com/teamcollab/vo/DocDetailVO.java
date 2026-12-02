package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 文档详情。contentJson 返回结构化对象而不是字符串，前端编辑器可直接用。
@Data
public class DocDetailVO {

    private Long id;

    private Long projectId;

    private Long parentId;

    private String title;

    // 块结构，唯一真相
    private Object contentJson;

    // 渲染后的 HTML（从块结构派生，可重建）
    private String contentHtml;

    private String status;

    private Integer versionNo;

    private Long editorId;

    private LocalDateTime updateTime;

    // 未解决的评论数，编辑器右上角红点
    private Integer openComments;
}
