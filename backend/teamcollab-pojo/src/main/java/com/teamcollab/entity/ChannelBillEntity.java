package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 渠道账单。对应 channel_bill。
// 平台级表（无 tenant_id），对账时按 (channel, trade_no, bill_type) 幂等导入。
@Data
@TableName("channel_bill")
public class ChannelBillEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String channel;

    private String tradeNo;

    // PAY 收款 / REFUND 退款
    private String billType;

    private BigDecimal amount;

    // 渠道手续费
    private BigDecimal fee;

    private LocalDateTime billTime;

    // 原始行
    private String rawBody;

    private LocalDateTime createTime;
}
