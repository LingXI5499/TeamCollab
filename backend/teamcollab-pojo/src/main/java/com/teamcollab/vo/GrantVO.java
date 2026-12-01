package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 只读授权出参。
// 前端要显示"还有多久失效"，所以带上 effectiveTo 与剩余分钟。
@Data
public class GrantVO {

    private Long id;

    private Long tenantId;

    private Long ticketId;

    private Long granteeId;

    private Long granterId;

    private String scope;

    private String reason;

    private String requestStatus;

    private Long requestedBy;

    private Long approvedBy;

    private LocalDateTime approvedAt;

    private String rejectReason;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    private String status;

    private LocalDateTime revokeTime;

    private LocalDateTime createTime;

    // 剩余有效分钟数，已失效为 0
    private Long remainMinutes;
}
