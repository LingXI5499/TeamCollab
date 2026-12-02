package com.teamcollab.service.rbac;

import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.pojo.vo.TenantRoleVO;

import java.util.List;

// 团队域 RBAC 管理：只管理当前租户的 3 个团队身份，不触碰平台与项目角色
public interface TenantRbacService {

    List<TenantRoleVO> listRoles();

    List<PermissionVO> listPermissions();

    List<TenantMenuVO> menuTree();

    void assignPermissions(Long roleId, RolePermissionAssignRequest request);

    void assignMenus(Long roleId, RoleMenuAssignRequest request);
}
