package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 新建文档评论入参。blockId 为空表示整篇评论。
@Data
public class DocCommentCreateDTO {

    @Size(max = 64, message = "块 ID 不能超过 64 字符")
    private String blockId;

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 1000, message = "评论不能超过 1000 字符")
    private String content;

    // 回复某条评论
    private Long replyToId;
}
