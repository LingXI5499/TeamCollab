package com.teamcollab.service.rbac;

import com.teamcollab.pojo.dto.PermissionSaveRequest;
import com.teamcollab.pojo.dto.PlatformMenuPatchRequest;
import com.teamcollab.pojo.dto.PlatformMenuSaveRequest;
import com.teamcollab.pojo.dto.PlatformRolePatchRequest;
import com.teamcollab.pojo.dto.PlatformRoleSaveRequest;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.PlatformMenuVO;
import com.teamcollab.pojo.vo.PlatformRoleVO;
import com.teamcollab.pojo.vo.RoleAssignResultVO;

import java.util.List;

// 平台域 RBAC 管理：权限目录、平台角色、平台菜单
public interface RbacManageService {

    List<PermissionVO> listPermissions(String scope);

    PermissionVO createPermission(PermissionSaveRequest request);

    PermissionVO updatePermission(Long id, PermissionSaveRequest request);

    void deletePermission(Long id);

    List<PlatformRoleVO> listRoles();

    PlatformRoleVO createRole(PlatformRoleSaveRequest request);

    void updateRole(Long id, PlatformRoleSaveRequest request);

    void deleteRole(Long id);

    void patchRole(Long id, PlatformRolePatchRequest request);

    RoleAssignResultVO assignRolePermissions(Long id, RolePermissionAssignRequest request);

    void assignRoleMenus(Long id, RoleMenuAssignRequest request);

    List<PlatformMenuVO> menuTree();

    PlatformMenuVO createMenu(PlatformMenuSaveRequest request);

    void updateMenu(Long id, PlatformMenuSaveRequest request);

    void patchMenu(Long id, PlatformMenuPatchRequest request);

    void deleteMenu(Long id);
}
