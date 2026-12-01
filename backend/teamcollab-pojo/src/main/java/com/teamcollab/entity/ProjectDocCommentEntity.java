package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 文档行内评论。对应 project_doc_comment。
// blockId 锚定到块：块被编辑后锚点仍在；解决后折叠不删除。
@Data
@TableName("project_doc_comment")
public class ProjectDocCommentEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long docId;

    // 锚定的块 ID，为空表示整篇评论
    private String blockId;

    private Long authorId;

    private String content;

    // 回复的评论
    private Long replyToId;

    // 1 已解决
    private Integer resolved;

    private Long resolvedBy;

    private LocalDateTime resolvedAt;

    private LocalDateTime createTime;

    private Integer isDeleted;
}
