package com.teamtask.websocket;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.pojo.entity.ChatChannelMember;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Slf4j
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final ChatChannelMemberMapper channelMemberMapper;

    private final Map<Long, Set<WebSocketSession>> channelSessions = new ConcurrentHashMap<>();
    private final Map<String, Set<Long>> sessionChannels = new ConcurrentHashMap<>();

    public ChatWebSocketHandler(ObjectMapper objectMapper, ChatChannelMemberMapper channelMemberMapper) {
        this.objectMapper = objectMapper;
        this.channelMemberMapper = channelMemberMapper;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode node = objectMapper.readTree(message.getPayload());
        String type = node.path("type").asText();
        if (!"SUBSCRIBE".equalsIgnoreCase(type)) {
            return;
        }
        long channelId = node.path("channelId").asLong();
        if (channelId <= 0) {
            return;
        }
        Long tenantId = (Long) session.getAttributes().get("tenantId");
        Long userId = (Long) session.getAttributes().get("userId");
        if (tenantId == null || userId == null) {
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        TenantContext.setTenantId(tenantId);
        try {
            Long count = channelMemberMapper.selectCount(new LambdaQueryWrapper<ChatChannelMember>()
                    .eq(ChatChannelMember::getChannelId, channelId)
                    .eq(ChatChannelMember::getUserId, userId));
            if (count == null || count == 0) {
                return;
            }
            channelSessions.computeIfAbsent(channelId, k -> new CopyOnWriteArraySet<>()).add(session);
            sessionChannels.computeIfAbsent(session.getId(), k -> ConcurrentHashMap.newKeySet()).add(channelId);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Set<Long> channels = sessionChannels.remove(session.getId());
        if (channels != null) {
            for (Long channelId : channels) {
                Set<WebSocketSession> sessions = channelSessions.get(channelId);
                if (sessions != null) {
                    sessions.remove(session);
                    if (sessions.isEmpty()) {
                        channelSessions.remove(channelId);
                    }
                }
            }
        }
    }

    public void broadcast(Long channelId, Object payload) {
        Set<WebSocketSession> sessions = channelSessions.get(channelId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        try {
            String text = objectMapper.writeValueAsString(Map.of("type", "MESSAGE", "data", payload));
            TextMessage message = new TextMessage(text);
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        synchronized (session) {
                            session.sendMessage(message);
                        }
                    } catch (Exception e) {
                        log.warn("WebSocket 发送失败: {}", e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("WebSocket 广播序列化失败", e);
        }
    }

    public Collection<WebSocketSession> sessions() {
        return channelSessions.values().stream().flatMap(Set::stream).toList();
    }
}
