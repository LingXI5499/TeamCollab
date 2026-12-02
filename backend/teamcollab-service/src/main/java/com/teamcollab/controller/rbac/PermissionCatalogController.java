package com.teamcollab.controller.rbac;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.PermissionSaveRequest;
import com.teamcollab.pojo.vo.PermissionVO;
import com.teamcollab.service.rbac.RbacManageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 权限目录：三域共用，平台域可维护
@RestController
@RequestMapping("/api")
public class PermissionCatalogController {

    private final RbacManageService rbacManageService;

    public PermissionCatalogController(RbacManageService rbacManageService) {
        this.rbacManageService = rbacManageService;
    }

    @GetMapping({"/permissions", "/platform/permissions"})
    @RequirePerm(value = {"platform:permission:view", "team:role:view", "project:role:view"},
            logical = RequirePerm.Logical.OR)
    public List<PermissionVO> listPermissions(@RequestParam(required = false) String scope) {
        return rbacManageService.listPermissions(scope);
    }

    @PostMapping({"/permissions", "/platform/permissions"})
    @RequirePerm("platform:permission:manage")
    @ResponseStatus(HttpStatus.CREATED)
    public PermissionVO createPermission(@Valid @RequestBody PermissionSaveRequest body) {
        return rbacManageService.createPermission(body);
    }

    @PutMapping({"/permissions/{id}", "/platform/permissions/{id}"})
    @RequirePerm("platform:permission:manage")
    public PermissionVO updatePermission(@PathVariable Long id,
                                         @Valid @RequestBody PermissionSaveRequest body) {
        return rbacManageService.updatePermission(id, body);
    }

    @DeleteMapping({"/permissions/{id}", "/platform/permissions/{id}"})
    @RequirePerm("platform:permission:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePermission(@PathVariable Long id) {
        rbacManageService.deletePermission(id);
    }
}
