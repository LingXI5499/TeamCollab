package com.teamcollab.controller.platform;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.PlatformApplyCreateDTO;
import com.teamcollab.dto.PlatformApplyRejectDTO;
import com.teamcollab.dto.PlatformTenantCreateDTO;
import com.teamcollab.dto.PlatformTenantUpdateDTO;
import com.teamcollab.pojo.vo.PlatformDashboardVO;
import com.teamcollab.pojo.vo.PlatformTenantApplyVO;
import com.teamcollab.pojo.vo.PlatformTenantVO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.platform.PlatformOperationsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 平台运营接口：看板、租户、开通申请。路径与 prototype/admin.html 的页面清单对齐
@RestController
@RequestMapping("/api/platform")
public class PlatformOperationsController {

    private final PlatformOperationsService platformOperationsService;

    public PlatformOperationsController(PlatformOperationsService platformOperationsService) {
        this.platformOperationsService = platformOperationsService;
    }

    @GetMapping("/dashboard")
    @RequirePerm("platform:tenant:list")
    public PlatformDashboardVO dashboard() {
        return platformOperationsService.dashboard();
    }

    @GetMapping("/tenants")
    @RequirePerm("platform:tenant:list")
    public PageResult<PlatformTenantVO> tenants(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String planCode,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return platformOperationsService.tenants(keyword, status, planCode, page, size);
    }

    @GetMapping("/tenants/{id}")
    @RequirePerm("platform:tenant:detail")
    public PlatformTenantVO tenantDetail(@PathVariable Long id) {
        return platformOperationsService.tenantDetail(id);
    }

    // 客服代建：先开租户壳，所有者激活后再由团队自己初始化
    @PostMapping("/tenants")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:tenant:create")
    public PlatformTenantVO createTenant(@Valid @RequestBody PlatformTenantCreateDTO request) {
        return platformOperationsService.createTenant(request);
    }

    @PutMapping("/tenants/{id}")
    @RequirePerm("platform:tenant:update")
    public PlatformTenantVO updateTenant(@PathVariable Long id,
                                         @Valid @RequestBody PlatformTenantUpdateDTO request) {
        return platformOperationsService.updateTenant(id, request);
    }

    // 启用 / 停用：仅两个状态，停用后租户成员所有业务接口统一 403
    @PutMapping("/tenants/{id}/status")
    @RequirePerm("platform:tenant:suspend")
    public PlatformTenantVO updateTenantStatus(@PathVariable Long id,
                                               @RequestBody java.util.Map<String, String> body) {
        return platformOperationsService.updateTenantStatus(id, body.get("status"));
    }

    @GetMapping("/tenant-applies")
    @RequirePerm("platform:onboarding:view")
    public PageResult<PlatformTenantApplyVO> applies(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return platformOperationsService.applies(status, page, size);
    }

    // 客服代录 / 演示自助申请，走同一张申请单，审批逻辑不分叉
    @PostMapping("/tenant-applies")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:onboarding:manage")
    public PlatformTenantApplyVO createApply(@Valid @RequestBody PlatformApplyCreateDTO request) {
        return platformOperationsService.createApply(request);
    }

    // 审批通过：开租户壳并回填申请单，失败整体回滚
    @PostMapping("/tenant-applies/{id}/approve")
    @RequirePerm("platform:onboarding:manage")
    public PlatformTenantVO approveApply(@PathVariable Long id) {
        return platformOperationsService.approveApply(id);
    }

    @PostMapping("/tenant-applies/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequirePerm("platform:onboarding:manage")
    public void rejectApply(@PathVariable Long id,
                            @Valid @RequestBody PlatformApplyRejectDTO request) {
        platformOperationsService.rejectApply(id, request.getReason());
    }
}
