package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 任务协作者，对应 task_collaborator
@Data
@TableName("task_collaborator")
public class TaskCollaboratorEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long taskId;
    private Long memberId;
    private LocalDateTime createTime;
}
