package com.teamcollab.controller.tenant;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.OffboardingApplyRequest;
import com.teamcollab.pojo.dto.OffboardingReviewRequest;
import com.teamcollab.pojo.vo.DataPackageVO;
import com.teamcollab.pojo.vo.OffboardingVO;
import com.teamcollab.service.tenant.TenantOffboardingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 租户注销与数据交付：OWNER 申请、平台审批、进度查询、数据包下载
@RestController
@RequestMapping("/api/teams/{teamId}/offboarding-requests")
public class TenantOffboardingController {

    private final TenantOffboardingService offboardingService;

    public TenantOffboardingController(TenantOffboardingService offboardingService) {
        this.offboardingService = offboardingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OffboardingVO apply(@PathVariable Long teamId, @Valid @RequestBody OffboardingApplyRequest body) {
        return offboardingService.apply(teamId, body);
    }

    @GetMapping
    public List<OffboardingVO> list(@PathVariable Long teamId) {
        return offboardingService.list(teamId);
    }

    @PutMapping("/{id}")
    @RequirePerm("platform:tenant:manage")
    public OffboardingVO review(@PathVariable Long teamId, @PathVariable Long id,
                                @Valid @RequestBody OffboardingReviewRequest body) {
        return offboardingService.review(teamId, id, body);
    }

    @GetMapping("/{id}/data-package")
    public DataPackageVO dataPackage(@PathVariable Long teamId, @PathVariable Long id) {
        return offboardingService.dataPackage(teamId, id);
    }
}
