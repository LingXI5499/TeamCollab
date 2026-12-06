package com.teamcollab.service.notification;

import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.NotificationVO;

// 通知服务。
// 两条入口：
//   1) dispatch：MQ 消费调用，按模板渲染后落站内信（event_id + receiver_id 去重）
//   2) 站内信查询与已读：前端通知中心用
// 文案不在这里拼：模板取自 notification_template，代码里只做变量替换。
public interface NotificationService {

    // 派发一条通知。eventId 用于去重，同一条事件重复消费不会重复发。
    void dispatch(NotificationDispatchDTO dispatch, String eventId);

    PageResult<NotificationVO> myNotifications(Integer readFlag, int page, int size);

    long unreadCount(Long receiverId);

    void markRead(Long id);

    void markAllRead();

    // 供导出完成等场景直接给指定成员发一条（内部走模板，不拼文案）
    void notifyMembers(NotificationDispatchDTO dispatch);
}
