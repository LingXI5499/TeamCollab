package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 阶段验收单，对应 phase_acceptance
@Data
@TableName("phase_acceptance")
public class PhaseAcceptanceEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long phaseId;
    private Integer round;
    private Long applicantId;
    private Long approverId;
    private String result;
    private String reason;
    private LocalDateTime appliedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createTime;
}
