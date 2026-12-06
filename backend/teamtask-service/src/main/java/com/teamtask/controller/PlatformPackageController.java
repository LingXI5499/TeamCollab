package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.PackageRequest;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.service.PlatformPackageService;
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
@RequestMapping("/api/platform/packages")
@RequiredArgsConstructor
public class PlatformPackageController {

    private final PlatformPackageService packageService;

    @GetMapping
    public Result<List<TenantPackage>> list() {
        return Result.ok(packageService.list());
    }

    @PostMapping
    public Result<TenantPackage> create(@Valid @RequestBody PackageRequest request) {
        return Result.ok(packageService.create(request));
    }

    @PutMapping("/{id}")
    public Result<TenantPackage> update(@PathVariable Long id, @Valid @RequestBody PackageRequest request) {
        return Result.ok(packageService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> disable(@PathVariable Long id) {
        packageService.disable(id);
        return Result.ok();
    }
}
