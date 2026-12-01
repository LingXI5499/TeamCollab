package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 操作/审计一本账。对应 operation_log。
// 只追加、不更新、不删除：审计记录能被改就失去取证价值。
// 本表 tenant_id 可为空（平台操作没有租户），已在 ignore-tables 中声明。
@Data
@TableName("operation_log")
public class OperationLogEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    // OPERATION / AUDIT / LOGIN / SECURITY
    private String logType;

    private Long tenantId;

    // PLATFORM_ADMIN / TENANT_MEMBER / SYSTEM / CHANNEL
    private String actorType;

    private Long actorId;

    // TENANT_CREATE / ORDER_PAID / ROLE_ASSIGN / ACCESS_DENIED
    private String action;

    private String objectType;

    private Long objectId;

    private String beforeJson;

    private String afterJson;

    // SUCCESS / FAIL / DENIED
    private String result;

    private String ip;

    private String traceId;

    private String remark;

    private LocalDateTime createTime;
}
