package com.teamcollab.websocket;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.service.doc.DocService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

// 文档协同 WebSocket 入口：/ws/docs?token=xxx&docId=123
//
// 定位是"纯中继"：把一端的 Yjs 更新帧原样转给同一篇文档的其他人。
// 为什么服务端不解析帧：Yjs 是 CRDT，合并逻辑在客户端，各端最终一致；
// 服务端跑一份 Yjs 只是为了给"晚加入的人"提供快照，而这件事由 REST 的
// content_json + 版本表已经覆盖（客户端定期 PUT /api/docs/{id}/content 落库）。
//
// 因此这里的正确性边界很明确：
//   ✅ 实时性（毫秒级传播）、多端一致（CRDT 保证）
//   ❌ 断线期间服务端不补帧——客户端重连后用 REST 拉最新内容再合并
// 接 y-java/Node sidecar 后，把 handleBinaryMessage 改成"先 apply 再转发"即可。
@Component
public class DocCollabWebSocketHandler extends AbstractWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(DocCollabWebSocketHandler.class);

    // 单帧上限 1MB：Yjs 增量通常几 KB，超过多半是客户端把整篇文档当增量发了
    private static final int MAX_FRAME_BYTES = 1024 * 1024;

    private final WsSessionRegistry registry;
    private final DocService docService;

    public DocCollabWebSocketHandler(WsSessionRegistry registry, DocService docService) {
        this.registry = registry;
        this.docService = docService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WsPrincipal principal = WsHandshakeInterceptor.principalOf(session);
        Long docId = docIdOf(session);
        if (principal == null || docId == null) {
            closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        if (!canAccess(principal, docId)) {
            // 无权访问就断开，不要留在群里看别人的编辑内容
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        registry.joinDoc(docId, session);
        // 按会话设置二进制帧上限：Yjs 增量通常几 KB，1MB 足够，超了直接断开
        try {
            session.setBinaryMessageSizeLimit(MAX_FRAME_BYTES);
        } catch (Exception ignored) {
            // 非标准容器可能不支持，忽略
        }
        log.debug("文档协同连接建立 docId={} member={} sessionId={}",
                docId, principal.getUserName(), session.getId());
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        Long docId = docIdOf(session);
        if (docId == null) {
            return;
        }
        if (message.getPayloadLength() > MAX_FRAME_BYTES) {
            log.warn("文档协同帧过大，已丢弃 docId={} size={}", docId, message.getPayloadLength());
            closeQuietly(session, CloseStatus.TOO_BIG_TO_PROCESS);
            return;
        }
        // 原样转发给同文档的其他连接（Yjs 的 update 是幂等的二进制增量）
        registry.relayToDocPeers(docId, session, message.getPayload());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long docId = docIdOf(session);
        if (docId == null) {
            return;
        }
        // 文本帧用于 awareness（光标位置、在线用户）等非结构化信息，同样原样转发
        registry.relayTextToDocPeers(docId, session, message.getPayload());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long docId = docIdOf(session);
        if (docId != null) {
            registry.leaveDoc(docId, session);
        }
        registry.removeEverywhere(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("文档协同传输异常 sessionId={} err={}", session.getId(), exception.getMessage());
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    // 文档校验：存在且属于当前租户（项目成员细粒度校验待线 2 的 project_member）
    private boolean canAccess(WsPrincipal principal, Long docId) {
        if (principal.getTenantId() == null) {
            return false;
        }
        LoginUser user = new LoginUser();
        user.setPrincipalType(principal.getPrincipalType());
        user.setPrincipalId(principal.getPrincipalId());
        user.setTenantId(principal.getTenantId());
        user.setTenantMemberId(principal.getMemberId());
        user.setUserName(principal.getUserName());

        boolean previousTenant = TenantContext.get() != null;
        try {
            TenantContext.set(principal.getTenantId());
            UserContext.set(user);
            docService.assertAccessible(docId);
            return true;
        } catch (Exception e) {
            log.debug("文档协同鉴权失败 docId={} err={}", docId, e.getMessage());
            return false;
        } finally {
            UserContext.clear();
            if (!previousTenant) {
                TenantContext.clear();
            }
        }
    }

    // docId 从握手 URI 的 query 里取（握手阶段已验签，这里只解析参数）
    private Long docIdOf(WebSocketSession session) {
        String query = session.getUri() == null ? null : session.getUri().getQuery();
        if (query == null) {
            return null;
        }
        for (String part : query.split("&")) {
            if (part.startsWith("docId=")) {
                try {
                    return Long.valueOf(part.substring("docId=".length()));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (Exception ignored) {
            // 连接已不可用，忽略
        }
    }
}
