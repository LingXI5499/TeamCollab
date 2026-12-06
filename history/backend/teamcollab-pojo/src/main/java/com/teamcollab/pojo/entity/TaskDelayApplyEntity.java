package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 任务延期申请，对应 task_delay_apply
@Data
@TableName("task_delay_apply")
public class TaskDelayApplyEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private String applyNo;
    private Long taskId;
    private Long applicantId;
    private LocalDate originalDue;
    private LocalDate newDue;
    private Integer delayDays;
    private Integer applyTimes;
    private String reason;
    private String remedyPlan;
    private Long approverId;
    private String status;
    private String rejectReason;
    private LocalDateTime appliedTime;
    private LocalDateTime approvedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
