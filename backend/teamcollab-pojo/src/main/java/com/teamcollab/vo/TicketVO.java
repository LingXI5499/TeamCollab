package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

// 工单出参。详情带上回复列表，列表页 replies 为空。
@Data
public class TicketVO {

    private Long id;

    private String ticketNo;

    private Long tenantId;

    private String category;

    private String title;

    private String content;

    private String priority;

    private String status;

    private Long submitterId;

    private String submitterType;

    private Long assigneeId;

    private Integer needGrant;

    private LocalDateTime firstResponseAt;

    private LocalDateTime resolveDueAt;

    private String slaStatus;

    private Integer csat;

    private String relatedOrderNo;

    private LocalDateTime resolveTime;

    private LocalDateTime closeTime;

    private LocalDateTime createTime;

    // 详情才有值
    private List<TicketReplyVO> replies;
}
