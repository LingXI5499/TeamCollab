package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

// 退款申请入参。
// amount 只是申请人填的"期望金额"，最终退款金额由服务端按剩余服务期重算，
// 所以这里允许为空。
@Data
public class RefundApplyDTO {

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    @NotBlank(message = "退款原因不能为空")
    @Size(max = 255, message = "退款原因不能超过 255 字符")
    private String reason;

    // DUPLICATE / CANCEL / SERVICE / OTHER
    private String reasonCode;

    // ORIGINAL 原路退回 / BANK 对公
    @NotBlank(message = "退款方式不能为空")
    private String way;

    @Size(max = 512, message = "凭证说明不能超过 512 字符")
    private String evidence;

    @Size(max = 512, message = "补充说明不能超过 512 字符")
    private String note;

    // 期望退款金额，仅记录，不参与计算
    private BigDecimal amount;
}
