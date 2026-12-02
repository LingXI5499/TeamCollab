package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.ProjectRbacVO;
import com.teamcollab.service.project.ProjectRbacService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 项目角色权限菜单：项目负责人可配置本项目，团队 OWNER/ADMIN 可兜底
@RestController
@RequestMapping("/api/projects/{projectId}/rbac")
public class ProjectRbacController {

    private final ProjectRbacService projectRbacService;

    public ProjectRbacController(ProjectRbacService projectRbacService) {
        this.projectRbacService = projectRbacService;
    }

    @GetMapping
    @RequirePerm(value = {"team:role:manage", "project:role:manage"}, logical = RequirePerm.Logical.OR)
    public ProjectRbacVO config(@PathVariable Long projectId) {
        return projectRbacService.config(projectId);
    }

    @PutMapping("/roles/{roleId}/permissions")
    @RequirePerm(value = {"team:role:manage", "project:role:manage"}, logical = RequirePerm.Logical.OR)
    public void assignPermissions(@PathVariable Long projectId,
                                  @PathVariable Long roleId,
                                  @RequestBody RolePermissionAssignRequest request) {
        projectRbacService.assignPermissions(projectId, roleId, request);
    }

    @PutMapping("/roles/{roleId}/menus")
    @RequirePerm(value = {"team:role:manage", "project:menu:manage"}, logical = RequirePerm.Logical.OR)
    public void assignMenus(@PathVariable Long projectId,
                            @PathVariable Long roleId,
                            @RequestBody RoleMenuAssignRequest request) {
        projectRbacService.assignMenus(projectId, roleId, request);
    }
}
