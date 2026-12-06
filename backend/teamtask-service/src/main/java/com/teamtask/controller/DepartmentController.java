package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.DepartmentRequest;
import com.teamtask.pojo.entity.Department;
import com.teamtask.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping
    public Result<List<Department>> list() {
        return Result.ok(departmentService.list());
    }

    @PostMapping
    public Result<Department> create(@Valid @RequestBody DepartmentRequest request) {
        return Result.ok(departmentService.create(request));
    }

    @PutMapping("/{id}")
    public Result<Department> update(@PathVariable Long id, @Valid @RequestBody DepartmentRequest request) {
        return Result.ok(departmentService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        departmentService.delete(id);
        return Result.ok();
    }
}
