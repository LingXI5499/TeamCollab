package com.teamcollab.mapper.project;

import com.teamcollab.pojo.vo.TenantMenuVO;
import com.teamcollab.vo.ProjectRoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目级 RBAC 配置：项目角色、权限、菜单，全部按 project_id 隔离
@Mapper
public interface ProjectRbacMapper {

    String selectProjectName(@Param("projectId") Long projectId);

    ProjectRoleVO selectRole(@Param("projectId") Long projectId, @Param("roleId") Long roleId);

    List<String> selectPermissionsByRole(@Param("projectId") Long projectId, @Param("roleId") Long roleId);

    List<Long> selectMenuIdsByRole(@Param("projectId") Long projectId, @Param("roleId") Long roleId);

    List<TenantMenuVO> selectMenus(@Param("projectId") Long projectId);

    int deleteRolePermissions(@Param("projectId") Long projectId, @Param("roleId") Long roleId);

    int insertRolePermission(@Param("projectId") Long projectId, @Param("roleId") Long roleId,
                             @Param("permCode") String permCode);

    int deleteRoleMenus(@Param("projectId") Long projectId, @Param("roleId") Long roleId);

    int insertRoleMenu(@Param("projectId") Long projectId, @Param("roleId") Long roleId,
                       @Param("menuId") Long menuId);

    int countMenusByIds(@Param("projectId") Long projectId, @Param("menuIds") List<Long> menuIds);
}
