package com.teamcollab.pojo.dto;

import lombok.Data;

import java.util.List;

// 平台账号改角色：涉及超管时只能走转让接口
@Data
public class PlatformAdminRoleAssignRequest {

    private List<String> roleCodes;
}
