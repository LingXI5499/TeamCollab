package com.teamcollab.listener;

import com.rabbitmq.client.Channel;
import com.teamcollab.config.RabbitConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.annotation.RabbitListener;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 消费者注册方式回归：@RabbitListener 必须落在 onMessage 方法上，类级注解不会被容器注册。
class ListenerAnnotationTest {

    private static final List<Class<?>> LISTENERS = List.of(
            ChatPushListener.class,
            NotifyListener.class,
            SearchSyncListener.class,
            ExportRunListener.class
    );

    @Test
    void listenerAnnotationMustBeOnMethod() throws Exception {
        for (Class<?> listener : LISTENERS) {
            Method method = listener.getMethod("onMessage", Message.class, Channel.class);
            RabbitListener annotation = method.getAnnotation(RabbitListener.class);
            assertNotNull(annotation, listener.getSimpleName() + " 的 @RabbitListener 必须在 onMessage 方法上");
            assertTrue(annotation.queues().length > 0, listener.getSimpleName() + " 必须声明监听队列");
        }
    }

    @Test
    void rabbitListenerInfrastructureMustBeEnabled() {
        assertNotNull(RabbitConfig.class.getAnnotation(EnableRabbit.class), "RabbitConfig 必须开启 @EnableRabbit");
    }
}
