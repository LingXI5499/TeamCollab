package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 通知模板出参。
@Data
public class NotificationTemplateVO {

    private Long id;

    private String templateCode;

    private String templateName;

    private String scene;

    private String channel;

    private String titleTpl;

    private String contentTpl;

    private String variablesJson;

    private Integer status;

    private LocalDateTime updateTime;
}
