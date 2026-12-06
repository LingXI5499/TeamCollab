package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 催收任务出参。
@Data
public class DunningTaskVO {

    private Long id;

    private Long tenantId;

    private String orderNo;

    private String stage;

    private String channel;

    private Integer remindCount;

    private LocalDateTime nextRunAt;

    private LocalDateTime lastRemindAt;

    private String status;

    private String note;

    private LocalDateTime createTime;
}
