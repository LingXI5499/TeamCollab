package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// 刷新会话：用 refresh token 换新 access token
@Data
public class RefreshTokenRequest {

    @NotBlank(message = "refreshToken 不能为空")
    private String refreshToken;
}
