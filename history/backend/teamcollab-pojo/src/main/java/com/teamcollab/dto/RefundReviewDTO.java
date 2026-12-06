package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 退款初审入参（平台客服）。
// 客服只核事实：订单是否真实支付、凭据是否齐全、是否已开票，不改金额。
@Data
public class RefundReviewDTO {

    @NotNull(message = "初审结论不能为空")
    private Boolean approved;

    @Size(max = 255, message = "说明不能超过 255 字符")
    private String comment;
}
