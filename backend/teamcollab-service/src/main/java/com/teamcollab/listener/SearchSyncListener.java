package com.teamcollab.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.teamcollab.context.TenantContext;
import com.teamcollab.service.common.IdempotentService;
import com.teamcollab.service.doc.DocIndexService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

// 检索索引同步消费者：绑定 task.*.* 与 doc.*.*。
// 当前没有独立的 ES 集群，所以它的职责是"把 content_json 重新派生为 content_md/content_html"，
// 让检索（MySQL LIKE）与导出的派生内容保持最新。
// 接 ES 后在这里加一步写索引即可，事件契约不用改。
@Component
public class SearchSyncListener extends AbstractIdempotentListener {

    private final DocIndexService docIndexService;

    public SearchSyncListener(IdempotentService idempotentService,
                              ObjectMapper objectMapper,
                              DocIndexService docIndexService) {
        super(idempotentService, objectMapper);
        this.docIndexService = docIndexService;
    }

    // 方法级监听，避免类级注解只注册空端点
    @Override
    @RabbitListener(queues = "${teamcollab.mq.queues.search-sync:q.search.sync}")
    public void onMessage(Message message, Channel channel) throws IOException {
        super.onMessage(message, channel);
    }

    @Override
    protected String consumerName() {
        return "search-sync";
    }

    @Override
    protected void handle(String eventId, JsonNode payload) {
        Long docId = longValue(payload, "docId");
        if (docId == null) {
            // 任务事件也走这条队列（task.*.*），没有 docId 就不是给文档索引的，直接跳过
            return;
        }
        Long tenantId = longValue(payload, "tenantId");
        if (tenantId != null) {
            TenantContext.runAs(tenantId, () -> docIndexService.refreshDerived(docId));
        } else {
            docIndexService.refreshDerived(docId);
        }
    }

    private Long longValue(JsonNode payload, String field) {
        if (!payload.hasNonNull(field)) {
            return null;
        }
        JsonNode node = payload.get(field);
        return node.isTextual() ? Long.valueOf(node.asText()) : node.asLong();
    }
}
