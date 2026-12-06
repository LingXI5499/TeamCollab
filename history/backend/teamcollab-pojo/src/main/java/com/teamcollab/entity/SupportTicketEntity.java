package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 客服工单。对应 support_ticket。
// 工单只记服务过程，不写业务表；要看业务正文必须走 support_grant 只读授权。
@Data
@TableName("support_ticket")
public class SupportTicketEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String ticketNo;

    // ACCOUNT / BILLING / INVITE / PERMISSION / BUSINESS
    private String category;

    private String title;

    private String content;

    // LOW / NORMAL / HIGH / URGENT
    private String priority;

    // OPEN / PROCESSING / WAITING / RESOLVED / CLOSED
    private String status;

    private Long submitterId;

    // TENANT_MEMBER / PLATFORM_ADMIN
    private String submitterType;

    // 处理客服 platform_admin.id
    private Long assigneeId;

    // 1 需要业务只读授权
    private Integer needGrant;

    // 首次响应时间，SLA 起点
    private LocalDateTime firstResponseAt;

    private LocalDateTime resolveDueAt;

    // NORMAL / AT_RISK / OVERDUE
    private String slaStatus;

    private Integer csat;

    private String relatedOrderNo;

    private Long escalatedTo;

    private Long closedBy;

    private LocalDateTime resolveTime;

    private LocalDateTime closeTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer isDeleted;
}
