package com.teamtask.controller;

import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.AssignRequest;
import com.teamtask.pojo.dto.CommentRequest;
import com.teamtask.pojo.dto.TaskActionRequest;
import com.teamtask.pojo.dto.TaskCreateRequest;
import com.teamtask.pojo.dto.TaskUpdateRequest;
import com.teamtask.pojo.entity.Task;
import com.teamtask.pojo.entity.TaskComment;
import com.teamtask.pojo.entity.TaskLog;
import com.teamtask.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    public Result<PageResult<Task>> list(@RequestParam(required = false) Long projectId,
                                         @RequestParam(required = false) Long assigneeId,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size) {
        return Result.ok(taskService.list(projectId, assigneeId, status, keyword, page, size));
    }

    @GetMapping("/my")
    public Result<PageResult<Task>> my(@RequestParam(required = false) String status,
                                       @RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "10") long size) {
        return Result.ok(taskService.my(status, page, size));
    }

    @PostMapping
    public Result<Task> create(@Valid @RequestBody TaskCreateRequest request) {
        return Result.ok(taskService.create(request));
    }

    @GetMapping("/{id}")
    public Result<Task> detail(@PathVariable Long id) {
        return Result.ok(taskService.detail(id));
    }

    @PutMapping("/{id}")
    public Result<Task> update(@PathVariable Long id, @RequestBody TaskUpdateRequest request) {
        return Result.ok(taskService.update(id, request));
    }

    @PostMapping("/{id}/assign")
    public Result<Task> assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return Result.ok(taskService.assign(id, request));
    }

    @PostMapping("/{id}/start")
    public Result<Task> start(@PathVariable Long id, @RequestBody(required = false) TaskActionRequest request) {
        return Result.ok(taskService.start(id, request));
    }

    @PostMapping("/{id}/complete")
    public Result<Task> complete(@PathVariable Long id, @RequestBody(required = false) TaskActionRequest request) {
        return Result.ok(taskService.complete(id, request));
    }

    @PostMapping("/{id}/archive")
    public Result<Task> archive(@PathVariable Long id, @RequestBody(required = false) TaskActionRequest request) {
        return Result.ok(taskService.archive(id, request));
    }

    @GetMapping("/{id}/comments")
    public Result<List<TaskComment>> comments(@PathVariable Long id) {
        return Result.ok(taskService.comments(id));
    }

    @PostMapping("/{id}/comments")
    public Result<TaskComment> comment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return Result.ok(taskService.addComment(id, request));
    }

    @GetMapping("/{id}/logs")
    public Result<List<TaskLog>> logs(@PathVariable Long id) {
        return Result.ok(taskService.logs(id));
    }
}
