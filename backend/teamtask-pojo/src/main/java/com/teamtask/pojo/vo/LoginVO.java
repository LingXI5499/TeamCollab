package com.teamtask.pojo.vo;

import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.enums.UserType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class LoginVO {
    private String token;
    private Long userId;
    private Long tenantId;
    private String username;
    private String nickname;
    private UserType userType;
    private MemberRole role;
    private String tenantCode;
    private String tenantName;
    private TenantStatus tenantStatus;
    private LocalDateTime subscriptionEndAt;
    private Integer seatLimit;
    private Integer projectLimit;
}
