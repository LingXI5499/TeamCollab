package com.teamcollab.pojo.vo;

import lombok.Data;

import java.util.List;

// 登录/刷新成功返回：双 Token + 用户 + 我的团队
@Data
public class LoginResultVO {

    private String accessToken;

    private String refreshToken;

    private long expiresIn;

    private UserBriefVO user;

    private List<TeamBriefVO> teams;
}
