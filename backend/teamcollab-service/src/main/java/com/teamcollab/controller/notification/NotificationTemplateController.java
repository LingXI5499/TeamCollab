package com.teamcollab.controller.notification;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.NotificationTemplateSaveDTO;
import com.teamcollab.service.notification.NotificationSettingService;
import com.teamcollab.vo.NotificationTemplateVO;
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

import java.util.List;

// 通知模板维护（超管）。
// 权限码用 platform:menu:manage：模板属于平台级配置，客服没有这个码。
@RestController
@RequestMapping("/api/platform/notification-templates")
public class NotificationTemplateController {

    private final NotificationSettingService settingService;

    public NotificationTemplateController(NotificationSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    @RequirePerm("platform:menu:manage")
    public List<NotificationTemplateVO> list(@RequestParam(required = false) String scene,
                                             @RequestParam(required = false) Integer status) {
        return settingService.listTemplates(scene, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:menu:manage")
    public NotificationTemplateVO create(@Valid @RequestBody NotificationTemplateSaveDTO dto) {
        return settingService.createTemplate(dto);
    }

    // 改文案或启停。编码与渠道不可改（它们是模板的对外契约）
    @PutMapping("/{id}")
    @RequirePerm("platform:menu:manage")
    public NotificationTemplateVO update(@PathVariable Long id,
                                        @Valid @RequestBody NotificationTemplateSaveDTO dto) {
        return settingService.updateTemplate(id, dto);
    }
}
