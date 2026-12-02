package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 退款事件时间线。对应 refund_event，只追加。
@Data
@TableName("refund_event")
public class RefundEventEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String refundNo;

    // APPLY / REVIEW / APPROVE / REJECT / REFUND / FAIL / RETRY
    private String eventType;

    private String fromStatus;

    private String toStatus;

    private String operatorType;

    private Long operatorId;

    private String payload;

    private LocalDateTime createTime;
}
