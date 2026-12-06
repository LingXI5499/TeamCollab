package com.teamcollab.mapper.rbac;

import com.teamcollab.pojo.vo.MenuNodeVO;
import com.teamcollab.pojo.vo.ProjectRoleRowVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 三域 RBAC 的查询出口，权限集合与菜单树都在 XML 里做 join
@Mapper
public interface RbacMapper {

    Long selectMemberId(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    Long selectMemberByIdInTenant(@Param("tenantId") Long tenantId, @Param("memberId") Long memberId);

    List<String> selectTenantRoleCodes(@Param("memberId") Long memberId);

    List<String> selectTenantPermissions(@Param("memberId") Long memberId);

    Long selectProjectMemberId(@Param("projectId") Long projectId, @Param("memberId") Long memberId);

    List<String> selectProjectRoleCodes(@Param("projectId") Long projectId, @Param("memberId") Long memberId);

    List<String> selectProjectPermissions(@Param("projectId") Long projectId, @Param("memberId") Long memberId);

    // BOSS 不是项目成员时，按项目内置角色取该角色权限，获得兜底管理能力
    List<String> selectProjectRolePermissions(@Param("projectId") Long projectId,
                                              @Param("roleCode") String roleCode);

    List<ProjectRoleRowVO> selectProjectRolesByMember(@Param("memberId") Long memberId);

    List<MenuNodeVO> selectTenantMenus(@Param("memberId") Long memberId);

    List<MenuNodeVO> selectProjectMenus(@Param("projectId") Long projectId, @Param("memberId") Long memberId);

    List<String> selectPlatformRoleCodes(@Param("adminId") Long adminId);

    List<String> selectPlatformPermissions(@Param("adminId") Long adminId);

    List<String> selectAllPlatformPermissions();

    List<MenuNodeVO> selectPlatformMenus(@Param("adminId") Long adminId);

    List<MenuNodeVO> selectAllPlatformMenus();
}
