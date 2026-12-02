package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 退款回调流水。对应 refund_notify。
// (channel, refund_trade_no) 唯一，与支付回调同样的幂等思路。
@Data
@TableName("refund_notify")
public class RefundNotifyEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String refundNo;

    private String channel;

    // 渠道退款流水号，幂等键
    private String refundTradeNo;

    private BigDecimal amount;

    private String rawBody;

    private Integer verifyPass;

    private LocalDateTime createTime;
}
