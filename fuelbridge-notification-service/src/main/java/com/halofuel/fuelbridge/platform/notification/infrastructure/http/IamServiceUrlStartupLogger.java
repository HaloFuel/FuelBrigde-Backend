package com.halofuel.fuelbridge.platform.notification.infrastructure.http;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Logs, once at startup, the IAM URL the service really uses and where it came from. While
 * {@code iam.service.url} falls back to FUELBRIDGE_API_URL (the monolith) when IAM_SERVICE_URL is not defined,
 * the log is how to tell, at a glance, whether this instance talks to the IAM service or to the monolith.
 */
@Slf4j
@Component
public class IamServiceUrlStartupLogger {

    static final String IAM_VARIABLE = "IAM_SERVICE_URL";
    static final String LEGACY_VARIABLE = "FUELBRIDGE_API_URL";

    private final String iamServiceUrl;
    private final boolean configuredExplicitly;

    public IamServiceUrlStartupLogger(@Value("${iam.service.url}") String iamServiceUrl, Environment environment) {
        this.iamServiceUrl = iamServiceUrl;
        this.configuredExplicitly = environment.containsProperty(IAM_VARIABLE);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logResolvedUrl() {
        if (configuredExplicitly) {
            log.info("IAM service URL: {} (from {})", iamServiceUrl, IAM_VARIABLE);
        } else {
            log.info("IAM service URL: {} ({} is not set: falling back to {}, the monolith)",
                    iamServiceUrl, IAM_VARIABLE, LEGACY_VARIABLE);
        }
    }
}
