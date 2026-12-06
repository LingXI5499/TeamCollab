package com.teamcollab.controller.notification;

import com.teamcollab.dto.NotificationPreferenceUpdateDTO;
import com.teamcollab.service.notification.NotificationSettingService;
import com.teamcollab.vo.NotificationPreferenceVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 我的通知偏好（场景 × 渠道开关）。
// 没有权限码：这是"我的"资源，登录即可读写自己的偏好。
// 站内信不可退订，服务端会强制置 1。
@RestController
@RequestMapping("/api/users/me/notification-preferences")
public class NotificationPreferenceController {

    private final NotificationSettingService settingService;

    public NotificationPreferenceController(NotificationSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public List<NotificationPreferenceVO> list() {
        return settingService.myPreferences();
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@Valid @RequestBody NotificationPreferenceUpdateDTO dto) {
        settingService.updateMyPreferences(dto);
    }
}
