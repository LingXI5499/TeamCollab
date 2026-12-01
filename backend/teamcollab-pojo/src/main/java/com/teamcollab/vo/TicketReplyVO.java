package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 工单回复出参。isInternal=1 的记录只会出现在客服视角。
@Data
public class TicketReplyVO {

    private Long id;

    private Long senderId;

    private String senderType;

    private String content;

    private Integer isInternal;

    private LocalDateTime createTime;
}
