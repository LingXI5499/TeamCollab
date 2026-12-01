package com.teamcollab.pojo.vo;

import lombok.Data;

// 角色绑定权限后的返回：与 api-design 示例保持一致
@Data
public class RoleAssignResultVO {

    private Long roleId;

    private Integer permCount;

    private Long rbacVersion;
}
