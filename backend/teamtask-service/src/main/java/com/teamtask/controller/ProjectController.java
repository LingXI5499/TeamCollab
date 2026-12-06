package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.ProjectCreateRequest;
import com.teamtask.pojo.dto.ProjectMemberRequest;
import com.teamtask.pojo.dto.ProjectUpdateRequest;
import com.teamtask.pojo.entity.Project;
import com.teamtask.pojo.entity.ProjectMember;
import com.teamtask.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public Result<List<Project>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String status) {
        return Result.ok(projectService.list(keyword, status));
    }

    @PostMapping
    public Result<Project> create(@Valid @RequestBody ProjectCreateRequest request) {
        return Result.ok(projectService.create(request));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(projectService.detail(id));
    }

    @PutMapping("/{id}")
    public Result<Project> update(@PathVariable Long id, @RequestBody ProjectUpdateRequest request) {
        return Result.ok(projectService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> archive(@PathVariable Long id) {
        projectService.archive(id);
        return Result.ok();
    }

    @GetMapping("/{id}/members")
    public Result<List<ProjectMember>> members(@PathVariable Long id) {
        return Result.ok(projectService.members(id));
    }

    @PostMapping("/{id}/members")
    public Result<ProjectMember> addMember(@PathVariable Long id, @Valid @RequestBody ProjectMemberRequest request) {
        return Result.ok(projectService.addMember(id, request));
    }

    @DeleteMapping("/{id}/members/{userId}")
    public Result<Void> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        projectService.removeMember(id, userId);
        return Result.ok();
    }
}
