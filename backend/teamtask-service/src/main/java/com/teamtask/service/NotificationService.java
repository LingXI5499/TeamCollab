package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.NotificationMapper;
import com.teamtask.pojo.entity.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;

    public List<Notification> list(Boolean unreadOnly) {
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, UserContext.userId())
                .orderByDesc(Notification::getId)
                .last("LIMIT 100");
        if (Boolean.TRUE.equals(unreadOnly)) {
            wrapper.eq(Notification::getIsRead, false);
        }
        return notificationMapper.selectList(wrapper);
    }

    public long unreadCount() {
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, UserContext.userId())
                .eq(Notification::getIsRead, false));
        return count == null ? 0 : count;
    }

    public void markRead(Long id) {
        Notification notification = notificationMapper.selectById(id);
        if (notification == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!notification.getUserId().equals(UserContext.userId())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        notification.setIsRead(true);
        notificationMapper.updateById(notification);
    }

    public void markAllRead() {
        notificationMapper.markAllRead(TenantContext.requireTenantId(), UserContext.userId());
    }

    public void create(Long userId, String type, String title, String content, String bizType, Long bizId) {
        if (userId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setTenantId(TenantContext.requireTenantId());
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setIsRead(false);
        notificationMapper.insert(notification);
    }
}
