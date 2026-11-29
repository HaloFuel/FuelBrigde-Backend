package com.halofuel.fuelbridge.platform.notification.infrastructure.http;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @summary Pruebas de la resolución de iam.service.url y de su registro al arrancar.
 * @remarks Carga el application.properties real con variables de entorno simuladas: debe usar IAM_SERVICE_URL
 * cuando está definida, caer a FUELBRIDGE_API_URL cuando no, y seguir fallando si no hay ninguna de las dos.
 * Verifica también que el arranque registra en INFO la URL resuelta y de dónde viene.
 * @author HaloFuel
 */
class IamServiceUrlResolutionTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void captureLog() {
        logger = (Logger) LoggerFactory.getLogger(IamServiceUrlStartupLogger.class);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void releaseLog() {
        logger.detachAppender(logs);
    }

    /** The real application.properties, behind the given environment variables (which take precedence). */
    private StandardEnvironment environmentWith(Map<String, Object> variables) throws IOException {
        var environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new ResourcePropertySource("classpath:application.properties"));
        environment.getPropertySources().addFirst(new MapPropertySource("variables", variables));
        return environment;
    }

    @Test
    void usesTheNewVariableWhenItIsDefined() throws IOException {
        var environment = environmentWith(Map.of("IAM_SERVICE_URL", "http://iam:8080", "FUELBRIDGE_API_URL", "http://platform:8080"));

        assertThat(environment.getProperty("iam.service.url")).isEqualTo("http://iam:8080");
    }

    @Test
    void fallsBackToTheLegacyVariableWhenTheNewOneIsMissing() throws IOException {
        var environment = environmentWith(Map.of("FUELBRIDGE_API_URL", "http://platform:8080"));

        assertThat(environment.getProperty("iam.service.url")).isEqualTo("http://platform:8080");
    }

    @Test
    void stillFailsToResolveWhenNeitherVariableIsDefined() throws IOException {
        var environment = environmentWith(Map.of());

        assertThatThrownBy(() -> environment.getProperty("iam.service.url"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FUELBRIDGE_API_URL");
    }

    @Test
    void logsTheNewServiceAtInfoWhenConfiguredExplicitly() throws IOException {
        var environment = environmentWith(Map.of("IAM_SERVICE_URL", "http://iam:8080", "FUELBRIDGE_API_URL", "http://platform:8080"));

        new IamServiceUrlStartupLogger(environment.getProperty("iam.service.url"), environment).logResolvedUrl();

        assertThat(logs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("INFO");
            assertThat(event.getFormattedMessage()).isEqualTo("IAM service URL: http://iam:8080 (from IAM_SERVICE_URL)");
        });
    }

    @Test
    void logsTheFallbackAtInfoSoItDoesNotGoUnnoticed() throws IOException {
        var environment = environmentWith(Map.of("FUELBRIDGE_API_URL", "http://platform:8080"));

        new IamServiceUrlStartupLogger(environment.getProperty("iam.service.url"), environment).logResolvedUrl();

        assertThat(logs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("INFO");
            assertThat(event.getFormattedMessage())
                    .startsWith("IAM service URL: http://platform:8080")
                    .contains("IAM_SERVICE_URL is not set")
                    .contains("falling back to FUELBRIDGE_API_URL");
        });
    }
}
