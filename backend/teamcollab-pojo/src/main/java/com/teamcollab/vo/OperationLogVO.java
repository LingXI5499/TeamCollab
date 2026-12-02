package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 审计日志出参。审计页面是只读的，所以没有可编辑字段。
@Data
public class OperationLogVO {

    private Long id;

    private String logType;

    private Long tenantId;

    private String actorType;

    private Long actorId;

    private String action;

    private String objectType;

    private Long objectId;

    private String result;

    private String ip;

    private String traceId;

    private String remark;

    private LocalDateTime createTime;
}
