package com.teamtask.pojo.dto;

import com.teamtask.common.enums.MemberRole;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MemberCreateRequest {
    @NotBlank(message = "用户名不能为空")
    private String username;
    private String nickname;
    @NotBlank(message = "初始密码不能为空")
    private String password;
    private MemberRole role = MemberRole.MEMBER;
    private Long departmentId;
    private Long positionId;
}
