package com.halofuel.fuelbridge.platform.iam.infrastructure.security.configuration;

import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the shared-kernel issuer of the short-lived JWT that IAM sends to the Ordering service. The subject
 * starts with the reserved "fuelbridge-" prefix, so the receiving side authenticates it as a service.
 */
@Configuration
public class ServiceTokenConfiguration {

    public static final String SERVICE_NAME = "fuelbridge-iam-service";

    @Bean
    public ServiceTokenIssuer serviceTokenIssuer(@Value("${authorization.jwt.secret}") String secret) {
        return new ServiceTokenIssuer(secret);
    }
}
