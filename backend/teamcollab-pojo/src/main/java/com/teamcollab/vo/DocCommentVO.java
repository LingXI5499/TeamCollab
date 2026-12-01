package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 文档评论出参。
@Data
public class DocCommentVO {

    private Long id;

    private Long docId;

    private String blockId;

    private Long authorId;

    private String content;

    private Long replyToId;

    private Integer resolved;

    private Long resolvedBy;

    private LocalDateTime resolvedAt;

    private LocalDateTime createTime;
}
