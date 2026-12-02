package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 租户订阅权益快照。对应 tenant_subscription。
// append-only：每次支付/退款都生成新的 seq 快照，把旧快照置 SUPERSEDED。
// 权益判定只看这张表最新的 ACTIVE 记录，不看订单状态——订单是流水，这里才是权益。
@Data
@TableName("tenant_subscription")
public class TenantSubscriptionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    // 快照序号，从 1 递增，(tenant_id, seq) 唯一
    private Integer seq;

    // 上一条快照，便于回溯权益变更链
    private Long prevId;

    private String planCode;

    private Integer planVersion;

    private Integer seatLimit;

    private Integer projectLimit;

    // 权益快照，含 storage/api 等，JSON 字符串
    private String featureJson;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    // ACTIVE / SUPERSEDED / REVOKED
    private String status;

    private String sourceOrderNo;

    private LocalDateTime createTime;
}
