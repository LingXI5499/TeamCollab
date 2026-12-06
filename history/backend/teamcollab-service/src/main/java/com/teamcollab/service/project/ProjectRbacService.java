package com.teamcollab.service.project;

import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.ProjectRbacVO;

// 项目级角色权限菜单配置：项目负责人可裁剪，团队 OWNER/ADMIN 可兜底管理
public interface ProjectRbacService {

    ProjectRbacVO config(Long projectId);

    void assignPermissions(Long projectId, Long roleId, RolePermissionAssignRequest request);

    void assignMenus(Long projectId, Long roleId, RoleMenuAssignRequest request);
}
