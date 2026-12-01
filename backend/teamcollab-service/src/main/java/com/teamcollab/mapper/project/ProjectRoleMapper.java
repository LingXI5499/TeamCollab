package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectRoleEntity;
import com.teamcollab.vo.ProjectRoleVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目角色数据访问
public interface ProjectRoleMapper extends BaseMapper<ProjectRoleEntity> {

    List<ProjectRoleVO> selectRoleList(@Param("projectId") Long projectId);

    // 建项目时从角色治理模板复制权限与菜单（平台级表，不参与租户隔离）
    String selectTemplatePermissionsJson(@Param("roleCode") String roleCode);

    String selectTemplateMenusJson(@Param("roleCode") String roleCode);

    int insertRolePermission(@Param("id") Long id,
                             @Param("tenantId") Long tenantId,
                             @Param("projectId") Long projectId,
                             @Param("roleId") Long roleId,
                             @Param("permCode") String permCode);

    int insertProjectMenu(@Param("id") Long id,
                          @Param("tenantId") Long tenantId,
                          @Param("projectId") Long projectId,
                          @Param("menuCode") String menuCode,
                          @Param("menuName") String menuName,
                          @Param("routePath") String routePath,
                          @Param("permCode") String permCode,
                          @Param("sortNo") Integer sortNo);

    int insertRoleMenu(@Param("id") Long id,
                       @Param("tenantId") Long tenantId,
                       @Param("projectId") Long projectId,
                       @Param("roleId") Long roleId,
                       @Param("menuId") Long menuId);
}
