package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 站内通知出参。
@Data
public class NotificationVO {

    private Long id;

    private String title;

    private String content;

    private String channel;

    private String templateCode;

    private String bizType;

    private Long bizId;

    private String linkUrl;

    private Integer readFlag;

    private String sendStatus;

    private LocalDateTime createTime;
}
