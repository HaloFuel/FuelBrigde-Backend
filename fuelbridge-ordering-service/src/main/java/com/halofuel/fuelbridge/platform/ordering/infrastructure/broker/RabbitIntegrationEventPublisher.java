package com.halofuel.fuelbridge.platform.ordering.infrastructure.broker;

import com.halofuel.fuelbridge.platform.ordering.application.outboundservices.IntegrationEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Broker-backed adapter of {@link IntegrationEventPublisher} (T10.04a): publishes each
 * Ordering event to the "order-events" topic exchange, with the event type as routing key,
 * so delivery survives Notification being down. The outbox relay uses it when
 * {@code ordering.events.publisher=rabbit}; see {@link RabbitPublisherConfiguration}.
 */
public class RabbitIntegrationEventPublisher implements IntegrationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public RabbitIntegrationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(OrderIntegrationEvent event) {
        rabbitTemplate.convertAndSend(OrderEventsRabbitConfiguration.EXCHANGE_NAME, event.eventType(), event);
    }
}
