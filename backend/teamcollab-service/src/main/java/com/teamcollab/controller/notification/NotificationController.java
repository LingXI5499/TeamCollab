package com.teamcollab.controller.notification;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.context.UserContext;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.notification.NotificationService;
import com.teamcollab.vo.NotificationVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// 站内通知接口。路径与权限码对齐 docs/api-design.md §7。
// 只能看自己的通知：receiverId 从登录态取，不接受前端传入，从根上杜绝越权读。
@RestController
@RequestMapping("/api/notices")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @RequirePerm("team:notification:view")
    public PageResult<NotificationVO> list(@RequestParam(required = false) Integer readFlag,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return notificationService.myNotifications(readFlag, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 未读数：前端红点，独立接口避免每次拉列表
    @GetMapping("/unread-count")
    @RequirePerm("team:notification:view")
    public Map<String, Object> unreadCount() {
        return Map.of("unread", notificationService.unreadCount(UserContext.tenantMemberId()));
    }

    @PostMapping("/{id}/read")
    @RequirePerm("team:notification:view")
    public void markRead(@PathVariable Long id) {
        notificationService.markRead(id);
    }

    @PostMapping("/read-all")
    @RequirePerm("team:notification:view")
    public void markAllRead() {
        notificationService.markAllRead();
    }
}
