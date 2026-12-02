package com.teamcollab.config;

import com.teamcollab.websocket.ChatBroadcastContainer;
import com.teamcollab.websocket.ChatRedisSubscriber;
import com.teamcollab.websocket.ChatWebSocketHandler;
import com.teamcollab.websocket.DocCollabWebSocketHandler;
import com.teamcollab.websocket.WsHandshakeInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

// WebSocket 接入配置。
//
// 两个入口：
//   /ws/chat?token=  群聊下行推送（订阅/心跳）
//   /ws/docs?token=&docId=  文档协同中继（Yjs 二进制帧）
//
// 鉴权在 WsHandshakeInterceptor 里做（浏览器的 WebSocket 不能自定义 Header，只能走 query token）。
// 跨域：开发期允许所有来源，生产必须收敛到前端域名——否则任意站点都能连上来发帧。
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatHandler;
    private final DocCollabWebSocketHandler docHandler;
    private final WsHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(ChatWebSocketHandler chatHandler,
                           DocCollabWebSocketHandler docHandler,
                           WsHandshakeInterceptor handshakeInterceptor) {
        this.chatHandler = chatHandler;
        this.docHandler = docHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatHandler, "/ws/chat")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns("*");

        registry.addHandler(docHandler, "/ws/docs")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns("*");
    }

    // 缓冲区上限不在这里配：ServletServerContainerFactoryBean 要求真实 Servlet 容器，
    // 在 @SpringBootTest(MOCK) 下会因缺少 ServerContainer 属性直接让上下文起不来。
    // 改为在 WsSessionRegistry 建连时按会话设置（见 ChatWebSocketHandler#afterConnectionEstablished）。

    // Redis 订阅容器：接收其它实例广播的群聊消息，写给本实例持有的连接。
    // 用带容错的子类：Redis 不可用时不让应用启动失败（见 ChatBroadcastContainer 注释）。
    @Bean
    public ChatBroadcastContainer chatBroadcastContainer(RedisConnectionFactory connectionFactory,
                                                         ChatRedisSubscriber subscriber) {
        return new ChatBroadcastContainer(connectionFactory, subscriber);
    }
}
