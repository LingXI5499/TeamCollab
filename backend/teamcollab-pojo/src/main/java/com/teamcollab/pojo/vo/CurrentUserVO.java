package com.teamcollab.pojo.vo;

import com.teamcollab.vo.TenantAccessVO;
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

    // 当前团队成员 ID（任务负责人字段用的是它），平台账号为空
    private Long tenantMemberId;

    private String tenantName;

    private String teamRole;

    private boolean emailVerified;

    private boolean phoneVerified;

    private boolean twoFactorEnabled;

    private java.util.List<ProjectRoleVO> projectRoles;

    // 租户成员才有：是否已充值、套餐到期时间；前端按此决定是否放行菜单
    private TenantAccessVO tenantAccess;
}
