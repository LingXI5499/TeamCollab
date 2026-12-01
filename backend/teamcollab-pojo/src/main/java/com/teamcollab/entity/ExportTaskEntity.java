package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 导出任务。对应 export_task。
// 所有导出都是异步的：请求线程只落任务（202 + taskId），执行在 MQ 消费里做，
// 大导出不能占用请求线程，否则一次导出就能把接口拖死。
@Data
@TableName("export_task")
public class ExportTaskEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String taskNo;

    // PROJECT_REPORT / TASK_LIST / MEMBER_LOAD / AUDIT_LOG / WIKI_PACKAGE / TENANT_DATA / ORDER_LIST
    private String exportType;

    private Long bizId;

    private String paramsJson;

    // XLSX / CSV / PDF / ZIP / MD
    private String format;

    // PENDING / RUNNING / SUCCESS / FAILED / EXPIRED
    private String status;

    private String fileKey;

    private Long fileSize;

    private Integer rowCount;

    private String errorMsg;

    // PLATFORM_ADMIN / TENANT_MEMBER
    private String requestedBy;

    private Long requesterId;

    private LocalDateTime requestedAt;

    private LocalDateTime finishedAt;

    // 文件过期时间，默认 7 天
    private LocalDateTime expireAt;

    private LocalDateTime createTime;
}
