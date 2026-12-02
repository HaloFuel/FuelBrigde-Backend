package com.halofuel.fuelbridge.platform.iam.infrastructure.notification;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** The temporary adapter only writes the token to the INFO log; it sends nothing. */
class LogOnlyPasswordResetNotifierTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(LogOnlyPasswordResetNotifier.class);
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attach() {
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    @Test
    void writesTheRecipientAndTheTokenAtInfoLevelAndSaysItSendsNothing() {
        var expiresAt = Instant.parse("2026-12-01T10:00:00Z");

        new LogOnlyPasswordResetNotifier().sendResetToken("ana@empresa.example", "3f6b0c52-8d1e-4a7b-9c5e-2b7a1d0f4e66", expiresAt);

        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains("ana@empresa.example",
                    "3f6b0c52-8d1e-4a7b-9c5e-2b7a1d0f4e66", "NOT sent by email");
        });
    }
}
