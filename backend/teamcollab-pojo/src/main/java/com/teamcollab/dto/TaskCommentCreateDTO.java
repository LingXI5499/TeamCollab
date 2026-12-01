package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 任务评论入参
@Data
public class TaskCommentCreateDTO {

    @NotBlank(message = "评论内容不能为空")
    private String content;

    private String contentType;
}
