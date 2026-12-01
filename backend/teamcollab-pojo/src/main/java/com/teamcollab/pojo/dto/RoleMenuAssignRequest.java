package com.teamcollab.pojo.dto;

import lombok.Data;

import java.util.List;

// 覆盖式绑定平台角色菜单：传空数组表示清空
@Data
public class RoleMenuAssignRequest {

    private List<Long> menuIds;
}
