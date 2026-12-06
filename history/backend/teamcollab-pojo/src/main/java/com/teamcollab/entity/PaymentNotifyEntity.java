package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 支付回调流水。对应 payment_notify。
// (channel, trade_no) 唯一键就是幂等键：渠道重复推同一笔回调时，
// 插入被唯一键挡住，业务只执行一次。
@Data
@TableName("payment_notify")
public class PaymentNotifyEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String orderNo;

    private String channel;

    // 渠道流水号，幂等键
    private String tradeNo;

    private BigDecimal amount;

    private String currency;

    // 原始报文，脱敏后存
    private String rawBody;

    // 1 验签通过
    private Integer verifyPass;

    // 1 已处理
    private Integer processed;

    private String failReason;

    private LocalDateTime processedAt;

    private LocalDateTime createTime;
}
