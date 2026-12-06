package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 任务评论，对应 task_comment
@Data
@TableName("task_comment")
public class TaskCommentEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long taskId;
    private Long memberId;
    private String content;
    private String contentType;
    private LocalDateTime createTime;
    @TableLogic
    private Integer isDeleted;
}
