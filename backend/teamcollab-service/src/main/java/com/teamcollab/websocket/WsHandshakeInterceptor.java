package com.teamcollab.websocket;

import com.teamcollab.context.TokenPayload;
import com.teamcollab.utils.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

// WS 握手鉴权。
//
// 为什么用 query 传 token 而不是 Header：浏览器原生 WebSocket API 不能自定义请求头，
// 只能靠 URL 参数或子协议。URL 会进日志，所以 token 必须是短期的 access token（2 小时）。
// 握手失败直接 401 拒绝，不建立连接——比"连上再踢"更省资源，也更难被刷。
@Component
public class WsHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger log = LoggerFactory.getLogger(WsHandshakeInterceptor.class);

    private static final String ATTR_PRINCIPAL = "wsPrincipal";

    private final JwtUtil jwtUtil;

    public WsHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = extractToken(request);
        if (token == null || token.isBlank()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            TokenPayload payload = jwtUtil.parse(token);
            WsPrincipal principal = new WsPrincipal(payload.getTenantId(), payload.getTenantMemberId(),
                    payload.getSubjectId(), payload.getPrincipalType(), payload.getUserName());
            attributes.put(ATTR_PRINCIPAL, principal);
            return true;
        } catch (Exception e) {
            // 过期/伪造/签名不对：一律拒绝，不区分原因（避免给探测者信息）
            log.debug("WS 握手 token 校验失败：{}", e.getMessage());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                              WebSocketHandler wsHandler, Exception exception) {
        // 握手成功后不需要额外动作：会话属性已在 beforeHandshake 里写入
    }

    // 从 query 取 token：/ws/chat?token=xxx
    private String extractToken(ServerHttpRequest request) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            return servletRequest.getServletRequest().getParameter("token");
        }
        String query = request.getURI().getQuery();
        if (query == null) {
            return null;
        }
        for (String part : query.split("&")) {
            if (part.startsWith("token=")) {
                return part.substring("token=".length());
            }
        }
        return null;
    }

    // 供 Handler 取身份
    public static WsPrincipal principalOf(org.springframework.web.socket.WebSocketSession session) {
        Object value = session.getAttributes().get(ATTR_PRINCIPAL);
        return value instanceof WsPrincipal principal ? principal : null;
    }
}
