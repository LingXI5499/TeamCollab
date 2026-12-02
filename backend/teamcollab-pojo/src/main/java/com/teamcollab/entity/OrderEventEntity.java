package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 订单事件时间线。对应 order_event。
// 只追加不改不删：出问题靠它复原"这单到底经历了什么"，对账与客服排障都要看。
@Data
@TableName("order_event")
public class OrderEventEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String orderNo;

    // CREATE / PAY_INIT / PAY_SUCCESS / GRANT / EFFECTIVE / REFUND / CLOSE
    private String eventType;

    private String fromStatus;

    private String toStatus;

    // SYSTEM / PLATFORM_ADMIN / TENANT_MEMBER / CHANNEL
    private String operatorType;

    private Long operatorId;

    // 事件负载，JSON 字符串
    private String payload;

    private LocalDateTime createTime;
}
