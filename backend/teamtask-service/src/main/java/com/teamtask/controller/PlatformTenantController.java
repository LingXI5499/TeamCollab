package com.teamtask.controller;

import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.TenantCreateRequest;
import com.teamtask.pojo.dto.TenantUpdateRequest;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.service.PlatformTenantService;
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

import java.util.Map;

@RestController
@RequestMapping("/api/platform/tenants")
@RequiredArgsConstructor
public class PlatformTenantController {

    private final PlatformTenantService tenantService;

    @GetMapping
    public Result<PageResult<Tenant>> page(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(tenantService.page(keyword, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(tenantService.detail(id));
    }

    @PostMapping
    public Result<Tenant> create(@Valid @RequestBody TenantCreateRequest request) {
        return Result.ok(tenantService.create(request));
    }

    @PutMapping("/{id}")
    public Result<Tenant> update(@PathVariable Long id, @RequestBody TenantUpdateRequest request) {
        return Result.ok(tenantService.update(id, request));
    }

    @PostMapping("/{id}/status")
    public Result<Void> status(@PathVariable Long id, @RequestParam TenantStatus status) {
        tenantService.updateStatus(id, status);
        return Result.ok();
    }
}
