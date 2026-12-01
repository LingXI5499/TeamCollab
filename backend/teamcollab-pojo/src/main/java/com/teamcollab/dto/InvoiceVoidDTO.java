package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 发票作废/红冲入参。作废必须写原因，留痕在 operation_log。
@Data
public class InvoiceVoidDTO {

    @NotBlank(message = "作废原因不能为空")
    @Size(max = 255, message = "作废原因不能超过 255 字符")
    private String reason;
}
