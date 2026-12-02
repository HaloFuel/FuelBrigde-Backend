package com.halofuel.fuelbridge.platform.steps;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory stand-in for Ordering's GET /api/v1/fuel-orders/company/{companyId}
 * (T10.06, TS-25 Scenario 3). It is registered on the same local HTTP server that
 * plays Identity &amp; Access, because Equipment reaches both through the API Gateway
 * URL. It returns the orders added by the scenario and records the Authorization
 * header it received, so the scenarios can check that the caller's JWT is forwarded.
 */
public final class FuelOrdersStub {

    private static final Map<Long, List<String>> ORDERS_BY_COMPANY = new ConcurrentHashMap<>();
    private static final AtomicLong ORDER_SEQUENCE = new AtomicLong(4100);
    private static volatile boolean available = true;
    private static volatile String lastAuthorization;

    private FuelOrdersStub() {
    }

    static void register(HttpServer server) {
        server.createContext("/api/v1/fuel-orders/company/", FuelOrdersStub::handle);
    }

    public static void addOrder(long companyId, long equipmentId, String status) {
        var order = "{\"id\":%d,\"companyId\":%d,\"providerId\":202,\"equipmentId\":%d,\"status\":\"%s\"}"
                .formatted(ORDER_SEQUENCE.incrementAndGet(), companyId, equipmentId, status);
        ORDERS_BY_COMPANY.computeIfAbsent(companyId, id -> new CopyOnWriteArrayList<>()).add(order);
    }

    public static void setAvailable(boolean isAvailable) {
        available = isAvailable;
    }

    public static String lastAuthorization() {
        return lastAuthorization;
    }

    public static void reset() {
        ORDERS_BY_COMPANY.clear();
        available = true;
        lastAuthorization = null;
    }

    private static void handle(HttpExchange exchange) throws IOException {
        lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
        if (!available) {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
            return;
        }
        var path = exchange.getRequestURI().getPath();
        var companyId = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
        var body = ("[" + String.join(",", ORDERS_BY_COMPANY.getOrDefault(companyId, List.of())) + "]")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
        exchange.close();
    }
}
