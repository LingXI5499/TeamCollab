package com.teamcollab.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.teamcollab.context.TenantContext;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.service.common.IdempotentService;
import com.teamcollab.service.notification.NotificationService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

// 通知消费者：绑定 *.notification.*
// 只做三件事：反序列化 → 切租户上下文 → 调 Service。
// 幂等、ack、异常交给 AbstractIdempotentListener，这里不重复实现。
//
// 消费异常<b>不吞</b>：模板缺失、数据库异常都往外抛，消息走退避队列，
// 3 轮仍失败进 DLQ，人工可见可重放。
@Component
public class NotifyListener extends AbstractIdempotentListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public NotifyListener(IdempotentService idempotentService,
                          ObjectMapper objectMapper,
                          NotificationService notificationService) {
        super(idempotentService, objectMapper);
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    // 方法级监听，确保 Spring AMQP 为每个队列创建容器并启动消费者
    @Override
    @RabbitListener(queues = "${teamcollab.mq.queues.notify:q.notify}")
    public void onMessage(Message message, Channel channel) throws IOException {
        super.onMessage(message, channel);
    }

    @Override
    protected String consumerName() {
        return "notify";
    }

    @Override
    protected void handle(String eventId, com.fasterxml.jackson.databind.JsonNode payload) throws Exception {
        NotificationDispatchDTO dispatch = objectMapper.treeToValue(payload, NotificationDispatchDTO.class);
        if (dispatch.getTenantId() == null) {
            // 没有租户就没法隔离，也无法定位收件人；属于生产端漏传，直接失败进死信
            throw new IllegalArgumentException("通知事件缺少 tenantId，eventId=" + eventId);
        }
        if (dispatch.getTemplateCode() == null || dispatch.getTemplateCode().isBlank()) {
            throw new IllegalArgumentException("通知事件缺少 templateCode，eventId=" + eventId);
        }
        // 消费线程没有登录上下文，必须显式切租户，否则租户拦截器会过滤掉所有数据
        TenantContext.runAs(dispatch.getTenantId(), () ->
                notificationService.dispatch(dispatch, eventId));
    }
}
