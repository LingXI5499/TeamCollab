package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 文档树节点。一次返回整棵树的扁平列表（带 parentId），前端自己组树：
// 比服务端递归省事，也避免层级写死。
@Data
public class DocTreeVO {

    private Long id;

    private Long parentId;

    private String title;

    private String status;

    private Integer versionNo;

    private Long editorId;

    private Integer sortNo;

    private LocalDateTime updateTime;
}
