package com.teamcollab.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.service.chat.ChatService;
import com.teamcollab.vo.ChatChannelVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.LinkedHashMap;
import java.util.Map;

// 群聊 WebSocket 入口：/ws/chat?token=xxx
//
// 职责边界（很重要，别做串）：
//   上行发送走 REST（POST /api/channels/{id}/messages）——要落库、幂等、鉴权、审计；
//   WS 只做下行推送 + 订阅管理 + 心跳。
// 所以这个 Handler 只处理三种帧：SUBSCRIBE / UNSUBSCRIBE / PING，不接受"发消息"帧。
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    // 心跳：客户端 30 秒一次，服务端回 PONG；两次不回客户端应重连
    private static final String TYPE_SUBSCRIBE = "SUBSCRIBE";
    private static final String TYPE_UNSUBSCRIBE = "UNSUBSCRIBE";
    private static final String TYPE_PING = "PING";

    private final WsSessionRegistry registry;
    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    public ChatWebSocketHandler(WsSessionRegistry registry, ChatService chatService,
                                ObjectMapper objectMapper) {
        this.registry = registry;
        this.chatService = chatService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WsPrincipal principal = WsHandshakeInterceptor.principalOf(session);
        if (principal == null) {
            // 理论上握手已拦，这里是兜底：没有身份立刻断开
            closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        log.debug("WS 连接建立 sessionId={} member={}", session.getId(), principal.getUserName());
        // 按会话设置帧上限：控制帧与单条群聊消息远小于 64KB，超了说明客户端在乱发
        try {
            session.setTextMessageSizeLimit(64 * 1024);
        } catch (Exception ignored) {
            // 非标准容器可能不支持，忽略即可（默认值也能用）
        }
        // 连上先回一个 CONNECTED，前端据此停止重连退避
        sendJson(session, Map.of("type", "CONNECTED", "memberId", principal.getMemberId()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        WsPrincipal principal = WsHandshakeInterceptor.principalOf(session);
        if (principal == null) {
            closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }

        String type;
        Long channelId;
        try {
            JsonNode frame = objectMapper.readTree(message.getPayload());
            type = frame.hasNonNull("type") ? frame.get("type").asText() : "";
            channelId = frame.hasNonNull("channelId") ? frame.get("channelId").asLong() : null;
        } catch (Exception e) {
            sendJson(session, Map.of("type", "ERROR", "message", "帧格式不合法"));
            return;
        }

        switch (type) {
            case TYPE_PING:
                sendJson(session, Map.of("type", "PONG"));
                return;
            case TYPE_SUBSCRIBE:
                if (channelId == null) {
                    sendJson(session, Map.of("type", "ERROR", "message", "缺少 channelId"));
                    return;
                }
                if (subscribe(principal, channelId, session)) {
                    sendJson(session, Map.of("type", "SUBSCRIBED", "channelId", channelId));
                }
                return;
            case TYPE_UNSUBSCRIBE:
                if (channelId != null) {
                    registry.leaveChannel(channelId, session);
                    sendJson(session, Map.of("type", "UNSUBSCRIBED", "channelId", channelId));
                }
                return;
            default:
                // 发送消息不走 WS：明确回错误，避免前端误以为发送成功
                sendJson(session, Map.of("type", "ERROR",
                        "message", "WS 只做下行推送，发送消息请调用 REST 接口"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        // 必须清理：否则内存里的 session 越积越多，广播时全是无效连接
        registry.removeEverywhere(session);
        log.debug("WS 连接关闭 sessionId={} status={}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WS 传输异常 sessionId={} err={}", session.getId(), exception.getMessage());
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    // 订阅前校验：频道必须属于该连接所在的租户
    // （项目成员的细粒度校验依赖线 2 的 project_member，接上后在这里补）
    private boolean subscribe(WsPrincipal principal, Long channelId, WebSocketSession session) {
        if (principal.getTenantId() == null || principal.getMemberId() == null) {
            sendJson(session, Map.of("type", "ERROR", "message", "缺少租户或成员身份"));
            return false;
        }
        LoginUser user = new LoginUser();
        user.setPrincipalType(principal.getPrincipalType());
        user.setPrincipalId(principal.getPrincipalId());
        user.setTenantId(principal.getTenantId());
        user.setTenantMemberId(principal.getMemberId());
        user.setUserName(principal.getUserName());

        // WS 回调线程没有经过 HTTP 过滤器，必须手动建立上下文，否则租户拦截器过滤不到数据
        boolean previousTenant = TenantContext.get() != null;
        try {
            TenantContext.set(principal.getTenantId());
            UserContext.set(user);
            ChatChannelVO channel = chatService.channel(channelId);
            if (channel == null) {
                sendJson(session, Map.of("type", "ERROR", "message", "频道不存在或无权访问"));
                return false;
            }
            registry.joinChannel(channelId, session);
            return true;
        } catch (Exception e) {
            log.warn("WS 订阅失败 channelId={} err={}", channelId, e.getMessage());
            sendJson(session, Map.of("type", "ERROR", "message", "订阅失败"));
            return false;
        } finally {
            UserContext.clear();
            if (!previousTenant) {
                TenantContext.clear();
            }
        }
    }

    private void sendJson(WebSocketSession session, Map<String, Object> frame) {
        if (!session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(frame)));
            }
        } catch (Exception e) {
            log.debug("WS 控制帧发送失败 sessionId={} err={}", session.getId(), e.getMessage());
        }
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (Exception ignored) {
            // 关闭失败无需处理：连接已经不可用了
        }
    }

    // 供 Redis 订阅者判断频道前缀是否属于群聊
    public static Map<String, Object> systemFrame(String event, Long channelId, Long messageId) {
        Map<String, Object> frame = new LinkedHashMap<>();
        frame.put("type", event);
        frame.put("channelId", channelId);
        frame.put("messageId", messageId);
        return frame;
    }
}
