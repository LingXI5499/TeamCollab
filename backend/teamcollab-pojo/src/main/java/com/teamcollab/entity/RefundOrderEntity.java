package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 退款单。对应 refund_order。
// 三段式：租户/客服申请 → 客服初审（核事实）→ 超管终审（定金额并发起退回）。
// 同单同时只能有一笔在途：靠数据库生成列 active_slot + uk_order_active 唯一键兜底，
// 所以本实体不能声明 activeSlot 字段（生成列不参与写入）。
@Data
@TableName("refund_order")
public class RefundOrderEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String refundNo;

    private String orderNo;

    private Long tenantId;

    // 退款前的权益快照，退款成功后据此回收权益
    private Long subscriptionId;

    // 需要红冲的发票
    private Long invoiceId;

    // 申请退款金额（申请人填，仅作参考）
    private BigDecimal amount;

    // 折算应退金额，服务端重算
    private BigDecimal refundAmount;

    // 已使用周期扣减
    private BigDecimal usedAmount;

    // 年付折扣扣回
    private BigDecimal discountBack;

    // 券抵扣，不退
    private BigDecimal couponAmount;

    // 渠道手续费
    private BigDecimal fee;

    private String reason;

    // DUPLICATE / CANCEL / SERVICE / OTHER
    private String reasonCode;

    private String note;

    private String evidence;

    // ORIGINAL 原路退回 / BANK 对公
    private String way;

    // APPLIED / REVIEWING / APPROVED / REFUNDING / REFUNDED / REJECTED / FAILED
    private String status;

    // 申请人主体：TENANT_MEMBER（组长申请）或 PLATFORM_ADMIN（客服代申请）
    // 两种主体分属不同账号表，所以必须用 applicant_type 区分，不能混用一列
    private String applicantType;

    private Long applicantId;

    // 初审人（平台客服）
    private Long reviewerId;

    // 终审人（超管），与初审人必须不同人（chk_refund_three_sep）
    private Long approverId;

    private String refundTradeNo;

    private Integer retryCount;

    // 乐观锁
    private Integer version;

    private LocalDateTime appliedTime;

    private LocalDateTime reviewedTime;

    private LocalDateTime approvedTime;

    private LocalDateTime refundedTime;

    private String rejectReason;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
