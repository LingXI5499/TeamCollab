package com.teamcollab.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 对账差异出参。
@Data
public class ReconDiffVO {

    private Long id;

    private String diffNo;

    private String channel;

    private String tradeNo;

    private String orderNo;

    private String diffType;

    private BigDecimal amount;

    private String status;

    private Long resolvedBy;

    private LocalDateTime resolvedAt;

    private String remark;

    private LocalDateTime createTime;
}
