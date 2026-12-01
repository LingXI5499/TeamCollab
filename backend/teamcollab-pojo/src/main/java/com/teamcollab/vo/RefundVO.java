package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 退款单出参。
// 金额字段全部由服务端算好返回，前端只展示不参与计算：
// refundAmount 是最终应退，usedAmount 是已用周期扣减，discountBack 是年付折扣扣回。
@Data
public class RefundVO {

    private Long id;

    private String refundNo;

    private String orderNo;

    private Long tenantId;

    private BigDecimal amount;

    private BigDecimal refundAmount;

    private BigDecimal usedAmount;

    private BigDecimal discountBack;

    private BigDecimal couponAmount;

    private BigDecimal fee;

    private String reason;

    private String reasonCode;

    private String note;

    private String evidence;

    private String way;

    private String status;

    private String applicantType;

    private Long applicantId;

    private Long reviewerId;

    private Long approverId;

    private String refundTradeNo;

    private LocalDateTime appliedTime;

    private LocalDateTime reviewedTime;

    private LocalDateTime approvedTime;

    private LocalDateTime refundedTime;

    private String rejectReason;

    private LocalDateTime createTime;
}
