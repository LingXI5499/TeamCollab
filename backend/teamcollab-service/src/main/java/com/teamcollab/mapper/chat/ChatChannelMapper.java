package com.teamcollab.mapper.chat;

import com.teamcollab.pojo.entity.ChatChannelEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 群聊频道数据访问。SQL 见 resources/mapper/chat/ChatChannelMapper.xml。
public interface ChatChannelMapper {

    int insert(ChatChannelEntity channel);

    ChatChannelEntity selectById(@Param("id") Long id);

    ChatChannelEntity selectByProjectAndCode(@Param("projectId") Long projectId,
                                             @Param("channelCode") String channelCode);

    List<ChatChannelEntity> selectByProject(@Param("projectId") Long projectId);

    int archive(@Param("id") Long id);
}
