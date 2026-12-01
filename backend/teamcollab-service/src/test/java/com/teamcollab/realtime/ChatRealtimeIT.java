package com.teamcollab.realtime;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.TokenPayload;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.MessageSendDTO;
import com.teamcollab.job.OutboxRelayJob;
import com.teamcollab.service.chat.ChatService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.JwtUtil;
import com.teamcollab.vo.ChatMessageVO;
import com.teamcollab.websocket.ChatBroadcastContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 群聊实时通道 + 通知投递的集成测试。
 *
 * 这个测试要证明的是"整条链路真的通了"，而不是"某个方法返回了 true"：
 *   1. 无 token 的 WebSocket 握手被拒
 *   2. 两个客户端订阅同一频道后，一条消息发出 → 落库 → outbox → 分发 → Redis → 两个客户端都收到 MESSAGE
 *   3. 通知事件 → outbox → 分发 → 消费者 → 站内信落库
 *
 * 运行前提：
 *   - MySQL（01-schema.sql + 03-seed.sql 已导入）
 *   - Redis 在 localhost:6379（推送分支靠它跨线程广播）
 *   - 不需要 RabbitMQ：MQ 走 memory 模式（OutboxRelayJob 进程内直投），
 *     这样"没有 broker 的机器"也能验证业务链路；broker 本身的可靠性由 MQ 自身的机制保证。
 *
 * 运行方式：
 *   mvn -pl teamcollab-service test -Dtest=ChatRealtimeIT -DDB_PASSWORD=你的密码
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        // 本机没有 RabbitMQ：outbox 走进程内分发，监听容器不启动
        "teamcollab.mq.mode=memory",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class ChatRealtimeIT {

    private static final Long TENANT_ID = 1L;
    private static final Long MEMBER_ID = 1L;
    private static final Long PROJECT_ID = 990001L;
    private static final Long CHANNEL_ID = 990002L;
    private static final String TENANT_MEMBER = "TENANT_MEMBER";

    @LocalServerPort
    private int port;

    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ChatService chatService;
    @Autowired
    private OutboxService outboxService;
    @Autowired
    private OutboxRelayJob outboxRelayJob;
    @Autowired
    private ChatBroadcastContainer broadcastContainer;

    private final List<WebSocketSession> sessions = new java.util.ArrayList<>();

    @BeforeEach
    void prepare() {
        // 没有外键约束，直接造一个频道即可（固定 ID，重复运行不重复插入）
        jdbcTemplate.update("INSERT INTO chat_channel (id, tenant_id, project_id, channel_code, channel_name,"
                        + " channel_type, status, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                        + " ON DUPLICATE KEY UPDATE channel_name = VALUES(channel_name)",
                CHANNEL_ID, TENANT_ID, PROJECT_ID, "group", "联调测试群", "PROJECT", "ACTIVE", MEMBER_ID);
    }

    @AfterEach
    void cleanup() throws Exception {
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                session.close();
            }
        }
        sessions.clear();
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    @DisplayName("没有 token 的 WebSocket 握手被拒绝")
    void handshakeWithoutTokenIsRejected() {
        StandardWebSocketClient client = new StandardWebSocketClient();
        ExecutionException error = assertThrows(ExecutionException.class, () ->
                client.execute(new CollectingHandler(), "ws://127.0.0.1:" + port + "/ws/chat")
                        .get(5, TimeUnit.SECONDS));
        // 握手失败的具体异常由容器包装，这里只断言"没连上"
        assertNotNull(error);
    }

    @Test
    @DisplayName("两个客户端订阅同一频道：一条消息发出后双方都收到 MESSAGE 帧")
    void messageIsPushedToAllSubscribers() throws Exception {
        // 推送依赖 Redis 订阅容器；没起来说明环境不完整，直接失败而不是静默跳过
        assertTrue(broadcastContainer.isRunning(), "群聊广播订阅未启动，检查 Redis 是否可用");

        CollectingHandler handlerA = new CollectingHandler();
        CollectingHandler handlerB = new CollectingHandler();
        WebSocketSession sessionA = connect(handlerA);
        WebSocketSession sessionB = connect(handlerB);

        // 两个连接都要先握手成功帧，再订阅
        awaitFrame(handlerA.queue, frame -> frame.contains("CONNECTED"), 5000);
        awaitFrame(handlerB.queue, frame -> frame.contains("CONNECTED"), 5000);
        subscribe(sessionA);
        subscribe(sessionB);
        awaitFrame(handlerA.queue, frame -> frame.contains("SUBSCRIBED"), 5000);
        awaitFrame(handlerB.queue, frame -> frame.contains("SUBSCRIBED"), 5000);

        // 发一条真实消息：走 Service → 落库 → 写 outbox
        ChatMessageVO saved = sendMessage("联调测试：这条消息应该被推到两个客户端");

        // 驱动 outbox 分发（memory 模式：进程内直投 → ChatPushListener → Redis → 订阅者 → WS）
        String frameA = awaitFrameAfterRelay(handlerA.queue,
                frame -> frame.contains("\"type\":\"MESSAGE\"") && frame.contains(String.valueOf(saved.getId())));
        String frameB = awaitFrameAfterRelay(handlerB.queue,
                frame -> frame.contains("\"type\":\"MESSAGE\"") && frame.contains(String.valueOf(saved.getId())));

        // ID 在 JSON 里是字符串（雪花 ID 超出 JS 安全整数，后端统一序列化成字符串），
        // 断言时把引号去掉再比对，避免被序列化细节绑住
        assertTrue(frameA.replace("\"", "").contains("channelId:" + CHANNEL_ID), frameA);
        assertTrue(frameB.replace("\"", "").contains("channelId:" + CHANNEL_ID), frameB);
    }

    @Test
    @DisplayName("通知事件经 outbox 投递后落成站内信")
    void notificationEventCreatesInboxRecord() {
        String orderNo = "IT-NOTIFY-" + System.currentTimeMillis();

        // 造一条"支付成功"通知事件：与 PaymentServiceImpl 走同一条路径（只写 outbox，不直接发 MQ）
        TenantContext.runAs(TENANT_ID, () -> {
            Map<String, Object> variables = new HashMap<>();
            variables.put("orderNo", orderNo);
            variables.put("amount", "2294.40");
            variables.put("planCode", "TEAM");
            variables.put("periodEnd", "2027-12-01");

            // payload 的键必须与 NotificationDispatchDTO 的字段名一致：
            // 消费端是 objectMapper.treeToValue(payload, NotificationDispatchDTO.class)
            Map<String, Object> payload = new HashMap<>();
            payload.put("tenantId", TENANT_ID);
            payload.put("templateCode", "ORDER_PAID");
            payload.put("scene", "BILLING");
            payload.put("receivers", "EXPLICIT");
            payload.put("receiverIds", List.of(MEMBER_ID));
            payload.put("bizType", "ORDER");
            payload.put("bizNo", orderNo);
            payload.put("linkUrl", "/billing");
            payload.put("variables", variables);
            // 路由键必须命中 q.notify 的绑定 *.notification.*
            outboxService.append("ORDER", orderNo, "PAYMENT_SUCCESS", "billing.notification.paid", payload);
        });

        // 分发并等待落库（outbox 一批可能包含其他事件，最多驱动 10 轮）
        Integer count = 0;
        for (int i = 0; i < 10; i++) {
            outboxRelayJob.relayOnce();
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM notification WHERE tenant_id = ? AND template_code = 'ORDER_PAID'"
                            + " AND content LIKE ?",
                    Integer.class, TENANT_ID, "%" + orderNo + "%");
            if (count != null && count > 0) {
                break;
            }
            sleep(300);
        }

        assertEquals(Integer.valueOf(1), count, "支付成功通知应落成 1 条站内信，实际 " + count);
        String title = jdbcTemplate.queryForObject(
                "SELECT title FROM notification WHERE tenant_id = ? AND content LIKE ? ORDER BY id DESC LIMIT 1",
                String.class, TENANT_ID, "%" + orderNo + "%");
        assertEquals("支付成功", title);
    }

    // ---- 辅助方法 ----

    private WebSocketSession connect(CollectingHandler handler) throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        String token = accessToken();
        WebSocketSession session = client
                .execute(handler, "ws://127.0.0.1:" + port + "/ws/chat?token=" + token)
                .get(5, TimeUnit.SECONDS);
        sessions.add(session);
        return session;
    }

    private void subscribe(WebSocketSession session) throws Exception {
        session.sendMessage(new TextMessage("{\"type\":\"SUBSCRIBE\",\"channelId\":" + CHANNEL_ID + "}"));
    }

    private ChatMessageVO sendMessage(String content) {
        LoginUser user = new LoginUser();
        user.setPrincipalType(TENANT_MEMBER);
        user.setPrincipalId(MEMBER_ID);
        user.setTenantId(TENANT_ID);
        user.setTenantMemberId(MEMBER_ID);
        user.setUserName("联调用户");

        MessageSendDTO dto = new MessageSendDTO();
        dto.setMsgType("TEXT");
        dto.setContent(content);
        dto.setClientMsgId("it-" + System.nanoTime());

        TenantContext.set(TENANT_ID);
        UserContext.set(user);
        try {
            return chatService.send(CHANNEL_ID, dto);
        } finally {
            UserContext.clear();
            TenantContext.clear();
        }
    }

    // 驱动 outbox 直到目标帧到达：一批 200 条，前面可能排着别的测试留下的待投递事件
    private String awaitFrameAfterRelay(BlockingQueue<String> queue, Predicate<String> matcher) {
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            outboxRelayJob.relayOnce();
            String frame = pollFrame(queue, matcher, 500);
            if (frame != null) {
                return frame;
            }
        }
        throw new AssertionError("等待推送帧超时，期待的匹配条件未出现");
    }

    private String awaitFrame(BlockingQueue<String> queue, Predicate<String> matcher, long timeoutMs) {
        String frame = pollFrame(queue, matcher, timeoutMs);
        if (frame == null) {
            throw new AssertionError("等待 WebSocket 帧超时");
        }
        return frame;
    }

    // 队列里可能混着别的帧（PONG、其它频道的消息），只取匹配的那一条
    private String pollFrame(BlockingQueue<String> queue, Predicate<String> matcher, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                String frame = queue.poll(100, TimeUnit.MILLISECONDS);
                if (frame != null && matcher.test(frame)) {
                    return frame;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private String accessToken() {
        TokenPayload payload = new TokenPayload();
        payload.setSubjectId(MEMBER_ID);
        payload.setPrincipalType(TENANT_MEMBER);
        payload.setTenantId(TENANT_ID);
        payload.setTenantMemberId(MEMBER_ID);
        payload.setUserName("联调用户");
        payload.setSessionId("it-session-" + MEMBER_ID);
        payload.setTokenType("ACCESS");
        return jwtUtil.createAccessToken(payload);
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 收集服务端下发的文本帧 */
    private static class CollectingHandler extends TextWebSocketHandler {
        private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            queue.add(message.getPayload());
        }
    }
}
