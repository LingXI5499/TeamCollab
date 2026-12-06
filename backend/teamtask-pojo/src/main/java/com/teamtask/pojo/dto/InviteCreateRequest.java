package com.teamtask.pojo.dto;

import com.teamtask.common.enums.MemberRole;
import lombok.Data;

@Data
public class InviteCreateRequest {
    private MemberRole role = MemberRole.MEMBER;
    private Long departmentId;
    private Long positionId;
    private Integer expiresInDays = 7;
}
