package com.teamcollab.controller.platform;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.PlatformAdminCreateRequest;
import com.teamcollab.pojo.dto.PlatformAdminRoleAssignRequest;
import com.teamcollab.pojo.dto.PlatformAdminStatusRequest;
import com.teamcollab.pojo.dto.PlatformAdminUpdateRequest;
import com.teamcollab.pojo.vo.PlatformAdminVO;
import com.teamcollab.service.platform.PlatformAdminService;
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

// 平台账号管理：CRUD、授角色与超管转让
@RestController
@RequestMapping("/api/platform/admins")
public class PlatformAdminController {

    private final PlatformAdminService platformAdminService;

    public PlatformAdminController(PlatformAdminService platformAdminService) {
        this.platformAdminService = platformAdminService;
    }

    @GetMapping
    @RequirePerm("platform:admin:view")
    public List<PlatformAdminVO> listAdmins() {
        return platformAdminService.listAdmins();
    }

    @PostMapping
    @RequirePerm("platform:admin:manage")
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformAdminVO createAdmin(@Valid @RequestBody PlatformAdminCreateRequest body) {
        return platformAdminService.createAdmin(body);
    }

    @PutMapping("/{id}")
    @RequirePerm("platform:admin:manage")
    public void updateAdmin(@PathVariable Long id, @RequestBody PlatformAdminUpdateRequest body) {
        platformAdminService.updateAdmin(id, body);
    }

    @PutMapping("/{id}/status")
    @RequirePerm("platform:admin:manage")
    public void updateStatus(@PathVariable Long id, @RequestBody PlatformAdminStatusRequest body) {
        platformAdminService.updateStatus(id, body);
    }

    @PutMapping("/{id}/roles")
    @RequirePerm("platform:admin:manage")
    public void assignRoles(@PathVariable Long id, @RequestBody PlatformAdminRoleAssignRequest body) {
        platformAdminService.assignRoles(id, body);
    }

    @PostMapping("/{id}/transfer")
    @RequirePerm("platform:admin:manage")
    public void transferSuperAdmin(@PathVariable Long id) {
        platformAdminService.transferSuperAdmin(id);
    }
}
