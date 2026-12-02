package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 发票。对应 invoice。
// 一张订单同时只能有一张有效票：active_slot 生成列 + uk_order_active 兜底。
// 作废（VOID）与红冲（RED）不占槽位，所以能再开一张。生成列不声明字段。
@Data
@TableName("invoice")
public class InvoiceEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String orderNo;

    private String invoiceNo;

    // NORMAL 普票 / SPECIAL 专票
    private String invoiceType;

    private String title;

    private String taxNo;

    // 价税合计
    private BigDecimal amount;

    private BigDecimal taxRate;

    private BigDecimal taxAmount;

    // PENDING / ISSUED / RED / VOID / REJECTED
    private String status;

    // 红冲票指向的原票
    private Long redOfInvoiceId;

    private String pdfKey;

    private Long applicantId;

    private LocalDateTime issuedTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
