package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.TenantProfileRequest;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantSubscription;
import com.teamtask.service.TenantService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/tenant")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @GetMapping
    public Result<Map<String, Object>> current() {
        return Result.ok(tenantService.current());
    }

    @PutMapping
    public Result<Tenant> update(@RequestBody TenantProfileRequest request) {
        return Result.ok(tenantService.updateProfile(request));
    }

    @GetMapping("/subscription")
    public Result<TenantSubscription> subscription() {
        return Result.ok(tenantService.subscription());
    }
}
