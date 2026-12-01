package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目申请单，对应 project_apply
@Data
@TableName("project_apply")
public class ProjectApplyEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private String applyNo;
    private String projectName;
    private String goal;
    private Long templateId;
    private Integer memberCount;
    private Long applicantId;
    private Long approverId;
    private String status;
    private String rejectReason;
    private Long projectId;
    private LocalDateTime applyTime;
    private LocalDateTime approveTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
