package com.teamcollab.pojo.vo;

import lombok.Data;

// 登录返回的用户摘要
@Data
public class UserBriefVO {

    private Long id;

    private String name;

    private String teamRole;
}
