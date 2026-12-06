package com.teamcollab.mapper.chat;

import com.teamcollab.pojo.entity.ChatMessageEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 群聊消息数据访问。SQL 见 resources/mapper/chat/ChatMessageMapper.xml。
// 游标分页而不是 offset：消息表会长到百万级，LIMIT offset 越翻越慢。
public interface ChatMessageMapper {

    int insert(ChatMessageEntity message);

    ChatMessageEntity selectById(@Param("id") Long id);

    // 弱网重发：按客户端幂等键找回已存在的那条，直接返回给前端
    ChatMessageEntity selectByClientMsgId(@Param("channelId") Long channelId,
                                          @Param("clientMsgId") String clientMsgId);

    // 往前翻（首屏与加载更多）：id < beforeId，倒序取
    List<ChatMessageEntity> selectBefore(@Param("channelId") Long channelId,
                                         @Param("beforeId") Long beforeId,
                                         @Param("size") int size);

    // 断线补齐：id > afterId，正序取
    List<ChatMessageEntity> selectAfter(@Param("channelId") Long channelId,
                                        @Param("afterId") Long afterId,
                                        @Param("size") int size);

    // 撤回：只允许发送人自己撤回
    int recall(@Param("id") Long id, @Param("senderId") Long senderId);

    // 未读数：游标之后、别人发的消息数
    int countUnread(@Param("channelId") Long channelId,
                    @Param("afterId") Long afterId,
                    @Param("selfId") Long selfId);

    Long selectMaxId(@Param("channelId") Long channelId);
}
