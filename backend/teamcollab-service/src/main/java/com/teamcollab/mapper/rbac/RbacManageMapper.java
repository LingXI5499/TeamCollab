package com.teamcollab.mapper.rbac;

import com.teamcollab.pojo.entity.PermissionEntity;
import com.teamcollab.pojo.entity.PlatformMenuEntity;
import com.teamcollab.pojo.entity.PlatformRoleEntity;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.pojo.vo.PlatformMenuVO;
import com.teamcollab.pojo.vo.PlatformRoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 平台域 RBAC 的写与管理查询：权限目录、平台角色、平台菜单
@Mapper
public interface RbacManageMapper {

    // ---------- 权限目录 ----------

    List<PermissionVO> selectPermissions(@Param("scope") String scope);

    PermissionEntity selectPermissionById(@Param("id") Long id);

    PermissionEntity selectPermissionByCode(@Param("permCode") String permCode);

    List<PermissionVO> selectPermissionsByCodes(@Param("codes") List<String> codes);

    int insertPermission(PermissionEntity entity);

    int updatePermission(PermissionEntity entity);

    int deletePermission(@Param("id") Long id);

    int countPlatformRoleRef(@Param("permCode") String permCode);

    int countTenantRoleRef(@Param("permCode") String permCode);

    int countProjectRoleRef(@Param("permCode") String permCode);

    int countMenuRef(@Param("permCode") String permCode);

    // ---------- 平台角色 ----------

    List<PlatformRoleVO> selectRoles();

    PlatformRoleEntity selectRoleById(@Param("id") Long id);

    PlatformRoleEntity selectRoleByCode(@Param("roleCode") String roleCode);

    int insertRole(PlatformRoleEntity entity);

    int updateRole(PlatformRoleEntity entity);

    int updateRoleStatus(@Param("id") Long id, @Param("status") Integer status);

    int softDeleteRole(@Param("id") Long id, @Param("updateTime") LocalDateTime updateTime);

    int countAdminsByRole(@Param("roleId") Long roleId);

    List<String> selectPermissionCodesByRole(@Param("roleId") Long roleId);

    List<Long> selectMenuIdsByRole(@Param("roleId") Long roleId);

    int deleteRolePermissions(@Param("roleId") Long roleId);

    int insertRolePermissions(@Param("roleId") Long roleId, @Param("codes") List<String> codes);

    int deleteRoleMenus(@Param("roleId") Long roleId);

    int insertRoleMenus(@Param("roleId") Long roleId, @Param("menuIds") List<Long> menuIds);

    // ---------- 平台菜单 ----------

    List<PlatformMenuVO> selectMenus();

    PlatformMenuEntity selectMenuById(@Param("id") Long id);

    PlatformMenuEntity selectMenuByCode(@Param("menuCode") String menuCode);

    int countMenuChildren(@Param("parentId") Long parentId);

    int countMenuRoles(@Param("menuId") Long menuId);

    int deleteMenuRoles(@Param("menuId") Long menuId);

    int insertMenu(PlatformMenuEntity entity);

    int updateMenu(PlatformMenuEntity entity);

    int updateMenuVisibleSort(@Param("id") Long id, @Param("visible") Integer visible,
                              @Param("sortNo") Integer sortNo);

    int softDeleteMenu(@Param("id") Long id, @Param("updateTime") LocalDateTime updateTime);
}
