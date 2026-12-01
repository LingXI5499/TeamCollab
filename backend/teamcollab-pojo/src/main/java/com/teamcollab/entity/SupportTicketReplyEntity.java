package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 工单回复。对应 support_ticket_reply。
// is_internal=1 是客服内部备注，租户侧查询必须过滤掉。
@Data
@TableName("support_ticket_reply")
public class SupportTicketReplyEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long ticketId;

    private Long senderId;

    // TENANT_MEMBER / PLATFORM_ADMIN / SYSTEM
    private String senderType;

    private String content;

    // 1 仅客服可见
    private Integer isInternal;

    private LocalDateTime createTime;
}
