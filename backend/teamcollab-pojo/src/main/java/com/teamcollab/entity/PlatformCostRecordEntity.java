package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 平台成本记录。对应 platform_cost_record。
// 只给超管看（platform:finance:profit:view），客服看不到成本与净利。
@Data
@TableName("platform_cost_record")
public class PlatformCostRecordEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String costNo;

    // PAYMENT_FEE / CLOUD / STORAGE / SMS / THIRD_PARTY / PAYROLL / MARKETING / ADMIN
    private String costType;

    private String costName;

    private BigDecimal amount;

    // 所属月 YYYY-MM
    private String period;

    private String allocationRule;

    private Long tenantId;

    private Long createdBy;

    private LocalDateTime createTime;
}
