package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ProjectCreateDTO;
import com.teamcollab.dto.ProjectUpdateDTO;
import com.teamcollab.service.project.ProjectService;
import com.teamcollab.vo.ProjectVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目接口，路径与 docs/api-design.md §4.2 对齐
@RestController
@RequestMapping("/api")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    // 项目列表，游标分页
    @RequirePerm("team:project:view")
    @GetMapping("/projects")
    public List<ProjectVO> listProjects(@RequestParam(value = "cursorId", required = false) Long cursorId,
                                        @RequestParam(value = "keyword", required = false) String keyword,
                                        @RequestParam(value = "status", required = false) String status,
                                        @RequestParam(value = "limit", required = false) Integer limit) {
        return projectService.listProjects(cursorId, keyword, status, limit);
    }

    // 项目详情 + 阶段摘要 + 进度
    @RequirePerm("project:view")
    @GetMapping("/projects/{id}")
    public ProjectVO getProject(@PathVariable("id") Long id) {
        return projectService.getProject(id);
    }

    // 直建项目：按模板初始化阶段、角色、权限
    @RequirePerm("team:project:create")
    @PostMapping("/projects")
    public ProjectVO createProject(@Valid @RequestBody ProjectCreateDTO dto) {
        return projectService.createProject(dto);
    }

    // 修改项目信息
    @RequirePerm("project:edit")
    @PutMapping("/projects/{id}")
    public ProjectVO updateProject(@PathVariable("id") Long id,
                                   @Valid @RequestBody ProjectUpdateDTO dto) {
        return projectService.updateProject(id, dto);
    }

    // 归档项目，全项目只读
    @RequirePerm("team:project:archive")
    @PostMapping("/projects/{id}/archive")
    public void archiveProject(@PathVariable("id") Long id) {
        projectService.archiveProject(id);
    }
}
