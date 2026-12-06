package com.teamtask.common.context;

import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.enums.UserType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {
    private Long userId;
    private Long tenantId;
    private String username;
    private String nickname;
    private UserType userType;
    private MemberRole role;
}
