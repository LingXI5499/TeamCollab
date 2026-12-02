package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;

// 支付回调处理结果。
// 渠道只看 success 与 message：success=false 时渠道会重推，所以只有"真的没处理成功"才回 false；
// 重复回调属于已处理成功，回 true，否则渠道会一直重推。
@Data
public class PaymentNotifyResultVO {

    private boolean success;

    private String message;

    // 本次是否真正记账（false 表示重复回调或非成功状态，仅留痕）
    private boolean firstProcessed;

    private String orderNo;

    private BigDecimal payableAmount;
}
