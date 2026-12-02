package com.teamcollab.mapper.notification;

import com.teamcollab.pojo.entity.NotificationPreferenceEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 通知偏好数据访问。SQL 见 resources/mapper/notification/NotificationPreferenceMapper.xml。
// uk_member_scene_channel 唯一，写入走 upsert，前端不用关心"有没有记录"。
public interface NotificationPreferenceMapper {

    List<NotificationPreferenceEntity> selectByMember(@Param("memberId") Long memberId);

    NotificationPreferenceEntity selectOne(@Param("memberId") Long memberId,
                                           @Param("scene") String scene,
                                           @Param("channel") String channel);

    // 有则改、无则插
    int upsert(NotificationPreferenceEntity preference);
}
