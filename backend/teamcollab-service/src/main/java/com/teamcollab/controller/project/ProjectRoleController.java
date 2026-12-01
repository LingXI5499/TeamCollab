package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.service.project.ProjectMemberService;
import com.teamcollab.vo.ProjectRoleVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目角色接口，路径与 docs/api-design.md §3.4 对齐
@RestController
@RequestMapping("/api")
public class ProjectRoleController {

    private final ProjectMemberService projectMemberService;

    public ProjectRoleController(ProjectMemberService projectMemberService) {
        this.projectMemberService = projectMemberService;
    }

    // 项目角色 + 权限数 + 成员数
    @RequirePerm("project:role:view")
    @GetMapping("/projects/{id}/roles")
    public List<ProjectRoleVO> listRoles(@PathVariable("id") Long id) {
        return projectMemberService.listRoles(id);
    }
}
