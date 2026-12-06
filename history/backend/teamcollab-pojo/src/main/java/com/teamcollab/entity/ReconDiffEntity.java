package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 对账差异池。对应 recon_diff。
// 对不上的先入池，不允许"对不上就直接改订单"——差异处理必须留处理人与说明。
@Data
@TableName("recon_diff")
public class ReconDiffEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String diffNo;

    private String channel;

    private String tradeNo;

    private String orderNo;

    // AMOUNT_MISMATCH / MISSING_ORDER / MISSING_BILL / FEE_DIFF
    private String diffType;

    private BigDecimal amount;

    // OPEN / RESOLVED / IGNORED
    private String status;

    private Long resolvedBy;

    private LocalDateTime resolvedAt;

    private String remark;

    private LocalDateTime createTime;
}
