package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

// 开票入参。
// 金额不采信前端：以订单实付（payable_amount）为准，服务端回填；
// 前端传的 amount 只在"部分开票"场景下作为上限校验的对象。
@Data
public class InvoiceIssueDTO {

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    // NORMAL 普票 / SPECIAL 专票
    @NotBlank(message = "发票类型不能为空")
    private String invoiceType;

    @NotBlank(message = "发票抬头不能为空")
    @Size(max = 128, message = "发票抬头不能超过 128 字符")
    private String title;

    @Size(max = 64, message = "纳税人识别号不能超过 64 字符")
    private String taxNo;

    // 税率百分比，如 6.00
    private BigDecimal taxRate;

    // 发票号，实际开票后回填；先落 PENDING 时可为空
    @Size(max = 64, message = "发票号不能超过 64 字符")
    private String invoiceNo;
}
