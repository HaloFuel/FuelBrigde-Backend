package com.halofuel.fuelbridge.platform.equipment.infrastructure.http;

import com.halofuel.fuelbridge.platform.equipment.application.outboundservices.EquipmentOrders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the fuel orders of a company through Ordering's existing REST contract
 * (GET /api/v1/fuel-orders/company/{companyId}), forwarding the caller's JWT, and
 * reports whether any order that is not closed still references the equipment.
 *
 * <p>If Ordering cannot be reached the deletion is not allowed: the service answers
 * 502 instead of deleting equipment whose orders could not be checked.</p>
 */
@Component
public class OrderingServiceEquipmentOrders implements EquipmentOrders {

    /** Order statuses after which the equipment is no longer needed by the order. */
    static final Set<String> CLOSED_STATUSES = Set.of("PAID", "DELIVERED", "CANCELLED");

    private static final ParameterizedTypeReference<List<Map<String, Object>>> ORDER_LIST =
            new ParameterizedTypeReference<>() { };

    private final RestClient client;

    public OrderingServiceEquipmentOrders(@Value("${ordering.service.url}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public boolean hasActiveOrders(Long companyId, Long equipmentId) {
        var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        var authorization = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
        List<Map<String, Object>> orders;
        try {
            orders = client.get().uri("/api/v1/fuel-orders/company/{companyId}", companyId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(ORDER_LIST);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ordering service unavailable", ex);
        }
        if (orders == null) {
            return false;
        }
        return orders.stream().anyMatch(order -> referencesEquipment(order, equipmentId) && isActive(order));
    }

    private static boolean referencesEquipment(Map<String, Object> order, Long equipmentId) {
        return order.get("equipmentId") instanceof Number id && id.longValue() == equipmentId;
    }

    private static boolean isActive(Map<String, Object> order) {
        return !CLOSED_STATUSES.contains(Objects.toString(order.get("status"), ""));
    }
}
