package com.teamcollab.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.teamcollab.service.audit.ExportService;
import com.teamcollab.service.common.IdempotentService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

// 导出执行消费者：绑定 export.requested。
// 请求线程只落任务，真正的生成在这里做——大导出不能占请求线程。
@Component
public class ExportRunListener extends AbstractIdempotentListener {

    private final ExportService exportService;

    public ExportRunListener(IdempotentService idempotentService,
                             ObjectMapper objectMapper,
                             ExportService exportService) {
        super(idempotentService, objectMapper);
        this.exportService = exportService;
    }

    // 方法级监听，确保容器启动后消费者注册到队列
    @Override
    @RabbitListener(queues = "${teamcollab.mq.queues.export-run:q.export.run}")
    public void onMessage(Message message, Channel channel) throws IOException {
        super.onMessage(message, channel);
    }

    @Override
    protected String consumerName() {
        return "export-run";
    }

    @Override
    protected void handle(String eventId, JsonNode payload) {
        if (!payload.hasNonNull("taskNo")) {
            throw new IllegalArgumentException("导出事件缺少 taskNo，eventId=" + eventId);
        }
        // 导出失败已在 Service 内落 FAILED 并写审计，这里不再抛异常触发重试：
        // 参数错误、行数超限这类失败重试多少次都一样，重试只会拖长队列
        exportService.execute(payload.get("taskNo").asText());
    }
}
