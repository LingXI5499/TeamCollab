package com.teamcollab.controller.platform;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.PlatformRolePatchRequest;
import com.teamcollab.pojo.dto.PlatformRoleSaveRequest;
import com.teamcollab.pojo.dto.RoleMenuAssignRequest;
import com.teamcollab.pojo.dto.RolePermissionAssignRequest;
import com.teamcollab.pojo.vo.PlatformRoleVO;
import com.teamcollab.pojo.vo.RoleAssignResultVO;
import com.teamcollab.service.rbac.RbacManageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 平台角色管理：CRUD、权限与菜单分配、启停
@RestController
@RequestMapping("/api/platform/roles")
public class PlatformRoleController {

    private final RbacManageService rbacManageService;

    public PlatformRoleController(RbacManageService rbacManageService) {
        this.rbacManageService = rbacManageService;
    }

    @GetMapping
    @RequirePerm("platform:role:view")
    public List<PlatformRoleVO> listRoles() {
        // MVP 平台侧只开放客服角色；超管是内置固定身份，不进角色列表
        return rbacManageService.listRoles().stream()
                .filter(role -> "PLATFORM_SUPPORT".equals(role.getRoleCode()))
                .toList();
    }

    @PostMapping
    @RequirePerm("platform:role:manage")
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformRoleVO createRole(@Valid @RequestBody PlatformRoleSaveRequest body) {
        if (body.getRoleCode() != null && !"PLATFORM_SUPPORT".equalsIgnoreCase(body.getRoleCode())) {
            throw com.teamcollab.exception.BusinessException.conflict("MVP 平台角色只保留客服角色");
        }
        body.setRoleCode("PLATFORM_SUPPORT");
        return rbacManageService.createRole(body);
    }

    @PutMapping("/{id}")
    @RequirePerm("platform:role:manage")
    public void updateRole(@PathVariable Long id, @Valid @RequestBody PlatformRoleSaveRequest body) {
        rbacManageService.updateRole(id, body);
    }

    @PatchMapping("/{id}")
    @RequirePerm("platform:role:manage")
    public void patchRole(@PathVariable Long id, @RequestBody PlatformRolePatchRequest body) {
        rbacManageService.patchRole(id, body);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("platform:role:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRole(@PathVariable Long id) {
        rbacManageService.deleteRole(id);
    }

    @PutMapping("/{id}/permissions")
    @RequirePerm("platform:role:manage")
    public RoleAssignResultVO assignPermissions(@PathVariable Long id,
                                                @RequestBody RolePermissionAssignRequest body) {
        return rbacManageService.assignRolePermissions(id, body);
    }

    @PutMapping("/{id}/menus")
    @RequirePerm("platform:menu:manage")
    public void assignMenus(@PathVariable Long id, @RequestBody RoleMenuAssignRequest body) {
        rbacManageService.assignRoleMenus(id, body);
    }
}
