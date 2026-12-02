package com.halofuel.fuelbridge.platform.ordering.infrastructure.broker;

import com.halofuel.fuelbridge.platform.ordering.application.outboundservices.IntegrationEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Selects RabbitMQ as the channel of the outbox relay when
 * {@code ordering.events.publisher=rabbit}. With the default value ({@code http}) the relay
 * keeps using NotificationServiceEventPublisher, so an environment without a broker still
 * delivers the notifications. Exactly one {@link IntegrationEventPublisher} is active.
 */
@Configuration
@ConditionalOnProperty(prefix = "ordering.events", name = "publisher", havingValue = "rabbit")
public class RabbitPublisherConfiguration {

    @Bean
    public IntegrationEventPublisher rabbitIntegrationEventPublisher(RabbitTemplate rabbitTemplate) {
        return new RabbitIntegrationEventPublisher(rabbitTemplate);
    }
}
