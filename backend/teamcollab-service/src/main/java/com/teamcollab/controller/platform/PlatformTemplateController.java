package com.teamcollab.controller.platform;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.PlatformTemplateSaveDTO;
import com.teamcollab.pojo.vo.PlatformTemplateVO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.platform.PlatformTemplateService;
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

// 平台模板管理：列表分页、草稿编辑、发布与下架
@RestController
@RequestMapping("/api/platform/project-templates")
public class PlatformTemplateController {

    private final PlatformTemplateService platformTemplateService;

    public PlatformTemplateController(PlatformTemplateService platformTemplateService) {
        this.platformTemplateService = platformTemplateService;
    }

    @GetMapping
    @RequirePerm("platform:template:view")
    public PageResult<PlatformTemplateVO> templates(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String publishStatus,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        return platformTemplateService.templates(keyword, publishStatus, page, size);
    }

    @GetMapping("/{id}")
    @RequirePerm("platform:template:view")
    public PlatformTemplateVO detail(@PathVariable Long id) {
        return platformTemplateService.detail(id);
    }

    @PostMapping("/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:template:manage")
    public PlatformTemplateVO createVersion(@PathVariable Long id) {
        return platformTemplateService.createVersion(id);
    }

    @PutMapping("/{id}")
    @RequirePerm("platform:template:manage")
    public PlatformTemplateVO saveDraft(@PathVariable Long id,
                                        @Valid @RequestBody PlatformTemplateSaveDTO request) {
        return platformTemplateService.saveDraft(id, request);
    }

    @PostMapping("/{id}/publish")
    @RequirePerm("platform:template:manage")
    public PlatformTemplateVO publish(@PathVariable Long id) {
        return platformTemplateService.publish(id);
    }

    @PostMapping("/{id}/offline")
    @RequirePerm("platform:template:manage")
    public PlatformTemplateVO offline(@PathVariable Long id) {
        return platformTemplateService.offline(id);
    }
}
