package com.teamcollab.mapper.rbac;

import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.pojo.vo.TenantRoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 团队域 RBAC 管理查询与写入：只允许改本租户的角色、权限、菜单
@Mapper
public interface TenantRbacMapper {

    List<TenantRoleVO> selectRoles(@Param("tenantId") Long tenantId);

    TenantRoleVO selectRole(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    List<String> selectPermissionsByRole(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    List<Long> selectMenuIdsByRole(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    List<TenantMenuVO> selectMenus(@Param("tenantId") Long tenantId);

    int countRoleMembers(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    int deleteRolePermissions(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    int insertRolePermission(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId,
                             @Param("permCode") String permCode);

    int deleteRoleMenus(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    int insertRoleMenu(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId,
                       @Param("menuId") Long menuId);

    // 校验菜单属于当前租户，防止跨租户授权
    int countMenusByIds(@Param("tenantId") Long tenantId, @Param("menuIds") List<Long> menuIds);
}
