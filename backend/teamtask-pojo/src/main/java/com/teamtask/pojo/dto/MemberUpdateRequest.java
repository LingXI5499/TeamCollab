package com.teamtask.pojo.dto;

import com.teamtask.common.enums.MemberRole;
import lombok.Data;

@Data
public class MemberUpdateRequest {
    private String nickname;
    private MemberRole role;
    private Long departmentId;
    private Long positionId;
    private Integer status;
    private String password;
}
