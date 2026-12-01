package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 导出任务出参。
@Data
public class ExportTaskVO {

    private Long id;

    private String taskNo;

    private String exportType;

    private Long bizId;

    private String format;

    private String status;

    private Long fileSize;

    private Integer rowCount;

    private String errorMsg;

    private LocalDateTime requestedAt;

    private LocalDateTime finishedAt;

    private LocalDateTime expireAt;
}
