package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 操作/审计一本账，对应 operation_log（只追加）
@Data
@TableName("operation_log")
public class OperationLogEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    // OPERATION/AUDIT/LOGIN/SECURITY
    private String logType;

    // 平台操作为空
    private Long tenantId;

    // PLATFORM_ADMIN/TENANT_MEMBER/SYSTEM/CHANNEL
    private String actorType;

    private Long actorId;

    private String action;

    private String objectType;

    private Long objectId;

    private String beforeJson;

    private String afterJson;

    // SUCCESS/FAIL/DENIED
    private String result;

    private String ip;

    private String traceId;

    private String remark;

    private LocalDateTime createTime;
}
