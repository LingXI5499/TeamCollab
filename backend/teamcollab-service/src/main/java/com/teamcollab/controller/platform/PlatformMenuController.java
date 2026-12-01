package com.teamcollab.controller.platform;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.pojo.dto.PlatformMenuPatchRequest;
import com.teamcollab.pojo.dto.PlatformMenuSaveRequest;
import com.teamcollab.pojo.vo.PlatformMenuVO;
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

// 平台菜单树：CRUD、排序与显隐
@RestController
@RequestMapping("/api/platform/menus")
public class PlatformMenuController {

    private final RbacManageService rbacManageService;

    public PlatformMenuController(RbacManageService rbacManageService) {
        this.rbacManageService = rbacManageService;
    }

    @GetMapping
    @RequirePerm("platform:menu:view")
    public List<PlatformMenuVO> menuTree() {
        return rbacManageService.menuTree();
    }

    @PostMapping
    @RequirePerm("platform:menu:manage")
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformMenuVO createMenu(@Valid @RequestBody PlatformMenuSaveRequest body) {
        return rbacManageService.createMenu(body);
    }

    @PutMapping("/{id}")
    @RequirePerm("platform:menu:manage")
    public void updateMenu(@PathVariable Long id, @Valid @RequestBody PlatformMenuSaveRequest body) {
        rbacManageService.updateMenu(id, body);
    }

    @PatchMapping("/{id}")
    @RequirePerm("platform:menu:manage")
    public void patchMenu(@PathVariable Long id, @RequestBody PlatformMenuPatchRequest body) {
        rbacManageService.patchMenu(id, body);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("platform:menu:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMenu(@PathVariable Long id) {
        rbacManageService.deleteMenu(id);
    }
}
