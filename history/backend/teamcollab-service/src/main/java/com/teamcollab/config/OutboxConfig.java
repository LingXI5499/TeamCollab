package com.teamcollab.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.job.OutboxRelayJob;
import com.teamcollab.mapper.outbox.OutboxEventMapper;
import com.teamcollab.mq.LocalEventBus;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.properties.MqProperties;
import com.teamcollab.utils.IdGenerator;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * outbox 装配。
 * <p>
 * {@link OutboxService} 与 {@link OutboxRelayJob} 都没有标 {@code @Service}/{@code @Component}，
 * 因为它们需要显式依赖装配，且要保证"业务侧只能拿到 OutboxService，拿不到 RabbitTemplate"。
 * <p>
 * {@code @EnableScheduling} 打开定时任务，投递器与清理任务靠它驱动。
 */
@Configuration
@EnableScheduling
public class OutboxConfig {

    @Bean
    public OutboxService outboxService(OutboxEventMapper mapper,
                                       IdGenerator idGenerator,
                                       ObjectMapper objectMapper) {
        return new OutboxService(mapper, idGenerator, objectMapper);
    }

    @Bean
    public OutboxRelayJob outboxRelayJob(OutboxEventMapper mapper,
                                         OutboxService outboxService,
                                         RabbitTemplate rabbitTemplate,
                                         MqProperties mqProperties,
                                         ObjectProvider<LocalEventBus> localEventBus) {
        return new OutboxRelayJob(mapper, outboxService, rabbitTemplate, mqProperties, localEventBus);
    }
}
