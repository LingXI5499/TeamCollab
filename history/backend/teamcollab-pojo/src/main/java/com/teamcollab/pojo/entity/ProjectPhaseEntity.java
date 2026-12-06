package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 项目阶段，对应 project_phase
@Data
@TableName("project_phase")
public class ProjectPhaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long projectId;
    private String phaseName;
    private Integer sortNo;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private Long ownerMemberId;
    private String acceptStatus;
    private Long retroProjectDocId;
    private Long acceptedBy;
    private LocalDateTime acceptedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer isDeleted;
}
