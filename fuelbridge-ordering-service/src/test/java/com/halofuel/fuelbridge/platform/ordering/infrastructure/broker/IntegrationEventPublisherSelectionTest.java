package com.halofuel.fuelbridge.platform.ordering.infrastructure.broker;

import com.halofuel.fuelbridge.platform.ordering.application.outboundservices.CompanyUsers;
import com.halofuel.fuelbridge.platform.ordering.application.outboundservices.IntegrationEventPublisher;
import com.halofuel.fuelbridge.platform.ordering.infrastructure.notification.NotificationServiceEventPublisher;
import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * T10.04b: ordering.events.publisher selects the only active channel of the outbox relay.
 * HTTP is the default so an environment without a broker keeps delivering notifications.
 */
class IntegrationEventPublisherSelectionTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(NotificationServiceEventPublisher.class, RabbitPublisherConfiguration.class)
            .withBean(CompanyUsers.class, () -> mock(CompanyUsers.class))
            .withBean(ServiceTokenIssuer.class, () -> mock(ServiceTokenIssuer.class))
            .withBean(RabbitTemplate.class, () -> mock(RabbitTemplate.class))
            .withPropertyValues("notification.service.url=http://127.0.0.1:1");

    @Test
    void theNotificationServiceIsTheDefaultChannel() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(IntegrationEventPublisher.class);
            assertThat(context.getBean(IntegrationEventPublisher.class))
                    .isInstanceOf(NotificationServiceEventPublisher.class);
        });
    }

    @Test
    void httpCanBeSelectedExplicitly() {
        runner.withPropertyValues("ordering.events.publisher=http").run(context -> {
            assertThat(context).hasSingleBean(IntegrationEventPublisher.class);
            assertThat(context.getBean(IntegrationEventPublisher.class))
                    .isInstanceOf(NotificationServiceEventPublisher.class);
        });
    }

    @Test
    void rabbitReplacesTheHttpChannelWhenSelected() {
        runner.withPropertyValues("ordering.events.publisher=rabbit").run(context -> {
            assertThat(context).hasSingleBean(IntegrationEventPublisher.class);
            assertThat(context.getBean(IntegrationEventPublisher.class))
                    .isInstanceOf(RabbitIntegrationEventPublisher.class);
        });
    }
}
