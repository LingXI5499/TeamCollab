package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.enums.MessageType;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ChatChannelMapper;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.mapper.ChatMessageMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.MessageRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatChannelMember;
import com.teamtask.pojo.entity.ChatMessage;
import com.teamtask.pojo.entity.TenantUser;
import com.teamtask.websocket.ChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatChannelMapper channelMapper;
    private final ChatChannelMemberMapper channelMemberMapper;
    private final ChatMessageMapper messageMapper;
    private final TenantUserMapper userMapper;
    private final ChatWebSocketHandler webSocketHandler;

    public List<ChatChannel> channels() {
        Long userId = UserContext.userId();
        List<ChatChannelMember> memberships = channelMemberMapper.selectList(
                new LambdaQueryWrapper<ChatChannelMember>().eq(ChatChannelMember::getUserId, userId));
        if (memberships.isEmpty()) {
            return List.of();
        }
        Map<Long, LocalDateTime> readMap = memberships.stream()
                .collect(Collectors.toMap(ChatChannelMember::getChannelId,
                        m -> m.getLastReadAt() == null ? LocalDateTime.MIN : m.getLastReadAt(),
                        (a, b) -> a));
        List<ChatChannel> channels = channelMapper.selectBatchIds(readMap.keySet());
        List<ChatChannel> result = new ArrayList<>();
        for (ChatChannel channel : channels) {
            ChatMessage last = messageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
                    .eq(ChatMessage::getChannelId, channel.getId())
                    .orderByDesc(ChatMessage::getId)
                    .last("LIMIT 1"));
            if (last != null) {
                channel.setLastMessage(last.getContent());
                channel.setLastMessageAt(last.getCreatedAt());
            }
            LocalDateTime lastRead = readMap.getOrDefault(channel.getId(), LocalDateTime.MIN);
            LambdaQueryWrapper<ChatMessage> unreadWrapper = new LambdaQueryWrapper<ChatMessage>()
                    .eq(ChatMessage::getChannelId, channel.getId())
                    .ne(ChatMessage::getSenderId, userId);
            if (!LocalDateTime.MIN.equals(lastRead)) {
                unreadWrapper.gt(ChatMessage::getCreatedAt, lastRead);
            }
            channel.setUnreadCount(messageMapper.selectCount(unreadWrapper));
            result.add(channel);
        }
        result.sort(Comparator.comparing(ChatChannel::getLastMessageAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    public List<ChatMessage> messages(Long channelId, int size) {
        requireMember(channelId);
        int limit = Math.min(Math.max(size, 1), 100);
        List<ChatMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getChannelId, channelId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + limit));
        List<ChatMessage> ordered = new ArrayList<>(messages);
        ordered.sort(Comparator.comparing(ChatMessage::getId));
        fillSender(ordered);
        return ordered;
    }

    public ChatMessage send(Long channelId, MessageRequest request) {
        requireMember(channelId);
        ChatMessage message = new ChatMessage();
        message.setTenantId(TenantContext.requireTenantId());
        message.setChannelId(channelId);
        message.setSenderId(UserContext.userId());
        message.setContent(request.getContent());
        message.setMsgType(request.getMsgType() == null ? MessageType.TEXT : request.getMsgType());
        message.setFileId(request.getFileId());
        messageMapper.insert(message);
        fillSender(List.of(message));
        webSocketHandler.broadcast(channelId, message);
        return message;
    }

    public void markRead(Long channelId) {
        Long userId = UserContext.userId();
        ChatChannelMember member = channelMemberMapper.selectOne(new LambdaQueryWrapper<ChatChannelMember>()
                .eq(ChatChannelMember::getChannelId, channelId)
                .eq(ChatChannelMember::getUserId, userId));
        if (member == null) {
            throw new BusinessException(ResultCode.NOT_MEMBER);
        }
        member.setLastReadAt(LocalDateTime.now());
        channelMemberMapper.updateById(member);
    }

    private void requireMember(Long channelId) {
        Long count = channelMemberMapper.selectCount(new LambdaQueryWrapper<ChatChannelMember>()
                .eq(ChatChannelMember::getChannelId, channelId)
                .eq(ChatChannelMember::getUserId, UserContext.userId()));
        if (count == null || count == 0) {
            throw new BusinessException(ResultCode.NOT_MEMBER);
        }
    }

    private void fillSender(List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            return;
        }
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        messages.forEach(m -> {
            m.setSenderName(names.get(m.getSenderId()));
            if (m.getFileId() != null) {
                m.setFileUrl("/api/files/" + m.getFileId() + "/download");
            }
        });
    }
}
