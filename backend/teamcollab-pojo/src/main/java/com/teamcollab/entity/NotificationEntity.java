package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 站内通知。对应 notification。
// (event_id, receiver_id) 唯一：同一条事件对同一个人只发一次，重复消费也不会重复打扰。
@Data
@TableName("notification")
public class NotificationEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    // 消费幂等键，来自 outbox 事件的 eventId
    private String eventId;

    // 接收人 tenant_member.id
    private Long receiverId;

    private String title;

    private String content;

    // IN_APP / EMAIL / SMS / WECHAT
    private String channel;

    private String templateCode;

    private String bizType;

    private Long bizId;

    private String linkUrl;

    // 1 已读
    private Integer readFlag;

    // PENDING / SENT / FAILED / READ
    private String sendStatus;

    private LocalDateTime sentAt;

    private Integer retryCount;

    private LocalDateTime createTime;
}
