package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.service.project.ProjectService;
import com.teamcollab.vo.ProjectTemplateVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目模板接口，路径与 docs/api-design.md §4.2 对齐
@RestController
@RequestMapping("/api")
public class ProjectTemplateController {

    private final ProjectService projectService;

    public ProjectTemplateController(ProjectService projectService) {
        this.projectService = projectService;
    }

    // 可用项目模板，按套餐过滤
    @RequirePerm("team:project:view")
    @GetMapping("/project-templates")
    public List<ProjectTemplateVO> listTemplates() {
        return projectService.listTemplates();
    }
}
