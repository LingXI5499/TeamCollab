package com.teamcollab.mapper.notification;

import com.teamcollab.pojo.entity.NotificationEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 站内通知数据访问。SQL 见 resources/mapper/notification/NotificationMapper.xml。
// (event_id, receiver_id) 唯一键由数据库保证，插入重复会抛 DuplicateKeyException，
// Service 捕获后按"已发送"处理——这是消费幂等的第二层。
public interface NotificationMapper {

    int insert(NotificationEntity notification);

    // 我的通知：readFlag 为空表示全部
    List<NotificationEntity> selectPageByReceiver(@Param("receiverId") Long receiverId,
                                                  @Param("readFlag") Integer readFlag,
                                                  @Param("offset") int offset,
                                                  @Param("size") int size);

    long countByReceiver(@Param("receiverId") Long receiverId,
                         @Param("readFlag") Integer readFlag);

    NotificationEntity selectById(@Param("id") Long id);

    // 单条已读：带 receiverId 条件，防止改别人的通知
    int markRead(@Param("id") Long id, @Param("receiverId") Long receiverId);

    int markAllRead(@Param("receiverId") Long receiverId);

    long countUnread(@Param("receiverId") Long receiverId);
}
