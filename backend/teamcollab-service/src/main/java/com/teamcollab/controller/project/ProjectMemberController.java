package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ProjectMemberRoleDTO;
import com.teamcollab.service.project.ProjectMemberService;
import com.teamcollab.vo.ProjectMemberVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目成员接口，路径与 docs/api-design.md §3.4 对齐
@RestController
@RequestMapping("/api")
public class ProjectMemberController {

    private final ProjectMemberService projectMemberService;

    public ProjectMemberController(ProjectMemberService projectMemberService) {
        this.projectMemberService = projectMemberService;
    }

    // 项目成员 + 项目角色
    @RequirePerm("project:member:view")
    @GetMapping("/projects/{id}/members")
    public List<ProjectMemberVO> listMembers(@PathVariable("id") Long id) {
        return projectMemberService.listMembers(id);
    }

    // 授项目角色，覆盖式，一人可多角色
    @RequirePerm("project:role:manage")
    @PutMapping("/projects/{id}/members/{memberId}/roles")
    public void assignRoles(@PathVariable("id") Long id,
                            @PathVariable("memberId") Long memberId,
                            @Valid @RequestBody ProjectMemberRoleDTO dto) {
        projectMemberService.assignRoles(id, memberId, dto);
    }
}
