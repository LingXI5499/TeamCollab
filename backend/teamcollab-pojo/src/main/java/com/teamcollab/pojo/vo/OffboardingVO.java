package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 注销单视图：前端只读展示，不返回敏感对象存储凭证
@Data
public class OffboardingVO {

    private Long id;

    private Long tenantId;

    private String requestNo;

    private String reason;

    private Long applicantId;

    private Long approverId;

    private String status;

    private Long packageSize;

    private LocalDateTime packageExpireAt;

    private LocalDateTime scheduledDeleteAt;

    private String rejectReason;

    private LocalDateTime completedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
