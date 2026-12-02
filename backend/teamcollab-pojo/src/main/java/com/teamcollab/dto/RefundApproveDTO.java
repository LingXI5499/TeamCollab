package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

// 退款终审入参（平台超管）。
// 超管可以下调退款金额（例如客户已使用部分服务），但不得高于服务端算出的应退上限，
// 复核在 Service 里做，不是信任前端。
@Data
public class RefundApproveDTO {

    @NotNull(message = "终审结论不能为空")
    private Boolean approved;

    // 可选的调整金额，为空则按服务端算出的应退金额执行
    private BigDecimal amount;

    @Size(max = 255, message = "说明不能超过 255 字符")
    private String comment;
}
