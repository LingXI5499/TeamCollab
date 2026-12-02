package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 客服业务只读授权。对应 support_grant。
// 硬约束：
//   1) 只能授予 *:view 类只读权限，写权限直接拒
//   2) 窗口 ≤24 小时（chk_grant_24h 兜底），到期自动失效
//   3) 必须由租户 OWNER/ADMIN 批准，撤销留痕
@Data
@TableName("support_grant")
public class SupportGrantEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long ticketId;

    // 被授权客服 platform_admin.id
    private Long granteeId;

    // 授权人 tenant_member.id（OWNER/ADMIN）
    private Long granterId;

    // 授权范围，如 task:read,project:view；不含写权限
    private String scope;

    private String reason;

    // REQUESTED / APPROVED / REJECTED / ACTIVE / EXPIRED / REVOKED
    private String requestStatus;

    // 申请人（客服）
    private Long requestedBy;

    // 批准人（租户）
    private Long approvedBy;

    private LocalDateTime approvedAt;

    private String rejectReason;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    // ACTIVE / EXPIRED / REVOKED
    private String status;

    private LocalDateTime revokeTime;

    private LocalDateTime createTime;
}
