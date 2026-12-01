package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 发票出参。
@Data
public class InvoiceVO {

    private Long id;

    private Long tenantId;

    private String orderNo;

    private String invoiceNo;

    private String invoiceType;

    private String title;

    private String taxNo;

    private BigDecimal amount;

    private BigDecimal taxRate;

    private BigDecimal taxAmount;

    private String status;

    // 红冲票会带上原票 ID，前端据此显示"红冲自 xxx"
    private Long redOfInvoiceId;

    private LocalDateTime issuedTime;

    private LocalDateTime createTime;
}
