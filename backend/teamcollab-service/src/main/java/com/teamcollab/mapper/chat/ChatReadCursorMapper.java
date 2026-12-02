package com.teamcollab.mapper.chat;

import com.teamcollab.pojo.entity.ChatReadCursorEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 已读游标数据访问。(channel_id, member_id) 唯一，写入走 upsert。
public interface ChatReadCursorMapper {

    ChatReadCursorEntity selectByChannelMember(@Param("channelId") Long channelId,
                                               @Param("memberId") Long memberId);

    // 上报已读：只允许往前推，不回退（用 GREATEST 保证）
    int upsert(ChatReadCursorEntity cursor);

    // 某项目下我在各频道的游标，未读数批量计算用
    List<ChatReadCursorEntity> selectByProject(@Param("projectId") Long projectId,
                                               @Param("memberId") Long memberId);
}
