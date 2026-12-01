package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 平台账号视图：带角色编码与角色名称
@Data
public class PlatformAdminVO {

    private Long id;

    private String username;

    private String realName;

    private String email;

    private String phone;

    private Integer status;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createTime;

    private List<String> roleCodes = new ArrayList<>();

    private List<String> roleNames = new ArrayList<>();
}
