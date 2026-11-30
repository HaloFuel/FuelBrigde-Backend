package com.halofuel.fuelbridge.platform.iam.infrastructure.http;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.halofuel.fuelbridge.platform.iam.application.outboundservices.CompanyOrderHistory;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderHistory;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderSummary;
import com.halofuel.fuelbridge.platform.iam.infrastructure.security.configuration.ServiceTokenConfiguration;
import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.LocalDate;
import java.util.Arrays;

/**
 * Reads GET /api/v1/fuel-orders/company/{id} and /provider/{id} from the order source with a service token.
 * Only six fields of each order are read; every other field of the answer is ignored, so IAM does not follow
 * the rest of Ordering's schema. Any failure (no connection, timeout, 4xx, 5xx, unreadable body) is answered as
 * an unavailable history and logged, never thrown: the company details must not fail because of Ordering.
 */
@Slf4j
@Component
public class OrderingServiceCompanyOrderHistory implements CompanyOrderHistory {

    private final ServiceTokenIssuer serviceTokens;
    private final RestClient client;

    public OrderingServiceCompanyOrderHistory(ServiceTokenIssuer serviceTokens,
                                              @Value("${ordering.service.url}") String baseUrl) {
        this.serviceTokens = serviceTokens;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public OrderHistory findByBuyerCompany(Long companyId) {
        return read("/api/v1/fuel-orders/company/{id}", companyId);
    }

    @Override
    public OrderHistory findByProviderCompany(Long providerId) {
        return read("/api/v1/fuel-orders/provider/{id}", providerId);
    }

    private OrderHistory read(String path, Long id) {
        String jwt = serviceTokens.issueFor(ServiceTokenConfiguration.SERVICE_NAME);
        try {
            var orders = client.get().uri(path, id)
                    .headers(headers -> headers.setBearerAuth(jwt))
                    .retrieve().body(OrderSnapshot[].class);
            if (orders == null) {
                return OrderHistory.of(java.util.List.of());
            }
            return OrderHistory.of(Arrays.stream(orders).map(OrderSnapshot::toSummary).toList());
        } catch (RestClientResponseException ex) {
            // A 4xx means the service token was refused or the route changed: a configuration problem.
            if (ex.getStatusCode().is4xxClientError()) {
                log.error("Order source rejected the request for {} (status {})", id, ex.getStatusCode().value());
            } else {
                log.warn("Order source failed for {} (status {})", id, ex.getStatusCode().value());
            }
            return OrderHistory.unavailable();
        } catch (RestClientException ex) {
            log.warn("Order source unavailable for {}: {}", id, ex.getClass().getSimpleName());
            return OrderHistory.unavailable();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record OrderSnapshot(Long id, Double requestedQuantity, Double totalPrice, String status,
                                 String deliveryAddress, LocalDate scheduledDate) {
        OrderSummary toSummary() {
            return new OrderSummary(id, requestedQuantity, totalPrice, status, deliveryAddress, scheduledDate);
        }
    }
}
