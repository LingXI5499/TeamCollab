package com.teamcollab.pojo.vo;

import lombok.Data;

// 当前用户资料：租户成员带团队信息，平台账号只带平台身份
@Data
public class CurrentUserVO {

    private Long id;

    private String name;

    private String email;

    private String phone;

    private String avatar;

    private String principalType;

    private Long tenantId;

    private String tenantName;

    private String teamRole;

    private boolean emailVerified;

    private boolean phoneVerified;

    private boolean twoFactorEnabled;

    private java.util.List<ProjectRoleVO> projectRoles;
}
