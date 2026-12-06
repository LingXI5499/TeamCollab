package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 任务，对应 task
@Data
@TableName("task")
public class TaskEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private String taskNo;
    private Long phaseId;
    private String taskTitle;
    private String taskDesc;
    private Long assigneeId;
    private Long creatorId;
    private Long verifierId;
    private String priority;
    private String status;
    private LocalDate dueDate;
    private LocalDateTime submittedAt;
    private LocalDateTime verifiedAt;
    private String rejectReason;
    private BigDecimal estimateHours;
    private BigDecimal actualHours;
    private String blockedReason;
    private LocalDateTime blockedAt;
    private LocalDateTime completedAt;
    private String labels;
    @Version
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
