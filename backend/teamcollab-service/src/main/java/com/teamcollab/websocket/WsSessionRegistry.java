package com.teamcollab.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

// WS 会话注册表：本实例内的"谁订阅了什么"。
//
// 为什么只做单实例内存表：多实例之间靠 Redis Pub/Sub 广播，
// 每个实例只负责自己持有的连接；不需要分布式注册表（也不需要一致性哈希）。
// 连接断开必须清理，否则会把消息发给已关闭的 session，日志里全是 broken pipe。
@Component
public class WsSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(WsSessionRegistry.class);

    // channelId → 订阅该频道的连接
    private final Map<Long, Set<WebSocketSession>> channelSessions = new ConcurrentHashMap<>();
    // docId → 正在协同该文档的连接
    private final Map<Long, Set<WebSocketSession>> docSessions = new ConcurrentHashMap<>();

    public void joinChannel(Long channelId, WebSocketSession session) {
        channelSessions.computeIfAbsent(channelId, k -> new CopyOnWriteArraySet<>()).add(session);
    }

    public void leaveChannel(Long channelId, WebSocketSession session) {
        Set<WebSocketSession> sessions = channelSessions.get(channelId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                channelSessions.remove(channelId);
            }
        }
    }

    // 把文本帧发给频道内所有连接（包括发送者自己：客户端靠 messageId 去重，
    // 这样"自己发的消息"也能走同一条渲染路径，减少一套分支）
    public void broadcastToChannel(Long channelId, String payload) {
        Set<WebSocketSession> sessions = channelSessions.get(channelId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        TextMessage message = new TextMessage(payload);
        for (WebSocketSession session : sessions) {
            sendText(session, message);
        }
    }

    public void joinDoc(Long docId, WebSocketSession session) {
        docSessions.computeIfAbsent(docId, k -> new CopyOnWriteArraySet<>()).add(session);
    }

    public void leaveDoc(Long docId, WebSocketSession session) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                docSessions.remove(docId);
            }
        }
    }

    // 文档协同：二进制增量转发给"同一文档的其他人"，不回给自己（Yjs 自己不需要回显）
    public void relayToDocPeers(Long docId, WebSocketSession from, ByteBuffer payload) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : sessions) {
            if (session.getId().equals(from.getId())) {
                continue;
            }
            sendBinary(session, payload);
        }
    }

    public void relayTextToDocPeers(Long docId, WebSocketSession from, String payload) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        TextMessage message = new TextMessage(payload);
        for (WebSocketSession session : sessions) {
            if (!session.getId().equals(from.getId())) {
                sendText(session, message);
            }
        }
    }

    // 连接关闭时调用：把它从所有频道与文档中摘掉
    public void removeEverywhere(WebSocketSession session) {
        channelSessions.forEach((channelId, sessions) -> sessions.remove(session));
        channelSessions.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        docSessions.forEach((docId, sessions) -> sessions.remove(session));
        docSessions.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    // 该成员在这个实例上的连接数，调试用
    public int channelCount() {
        return channelSessions.size();
    }

    private void sendText(WebSocketSession session, TextMessage message) {
        if (!session.isOpen()) {
            return;
        }
        try {
            // WebSocketSession 不是线程安全的：同一连接并发写会抛
            // "TEXT_PARTIAL_WRITING"。这里对 session 加锁串行化。
            synchronized (session) {
                session.sendMessage(message);
            }
        } catch (IOException | IllegalStateException e) {
            log.debug("WS 文本帧发送失败，连接可能已断开 sessionId={} err={}", session.getId(), e.getMessage());
        }
    }

    private void sendBinary(WebSocketSession session, ByteBuffer payload) {
        if (!session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new org.springframework.web.socket.BinaryMessage(payload));
            }
        } catch (IOException | IllegalStateException e) {
            log.debug("WS 二进制帧发送失败 sessionId={} err={}", session.getId(), e.getMessage());
        }
    }
}
