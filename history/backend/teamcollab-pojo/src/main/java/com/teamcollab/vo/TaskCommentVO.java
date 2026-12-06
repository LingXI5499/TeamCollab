package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 任务评论
@Data
public class TaskCommentVO {

    private Long id;
    private Long taskId;
    private Long memberId;
    private String memberName;
    private String content;
    private String contentType;
    private LocalDateTime createTime;
}
