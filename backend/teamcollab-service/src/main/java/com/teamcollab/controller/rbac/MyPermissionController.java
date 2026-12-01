package com.teamcollab.controller.rbac;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.AuthException;
import com.teamcollab.pojo.dto.PermissionCheckRequest;
import com.teamcollab.pojo.vo.MenuNodeVO;
import com.teamcollab.pojo.vo.PermissionSetVO;
import com.teamcollab.service.rbac.RbacService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// 我的权限：权限集合、菜单树与按钮级批量校验
@RestController
@RequestMapping("/api/users/me")
public class MyPermissionController {

    private final RbacService rbacService;

    public MyPermissionController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/permissions")
    public PermissionSetVO permissions(@RequestParam(required = false) Long projectId) {
        return rbacService.permissionSet(currentUser(), projectId);
    }

    @GetMapping("/menus")
    public List<MenuNodeVO> menus(@RequestParam(required = false) Long projectId) {
        return rbacService.menuTree(currentUser(), projectId);
    }

    @PostMapping("/permission-checks")
    public Map<String, Boolean> checkPermissions(@Valid @RequestBody PermissionCheckRequest body) {
        return rbacService.checkPermissions(currentUser(), body.getPermissions(), body.getProjectId());
    }

    private LoginUser currentUser() {
        LoginUser current = UserContext.get();
        if (current == null) {
            throw AuthException.unauthorized();
        }
        return current;
    }
}
