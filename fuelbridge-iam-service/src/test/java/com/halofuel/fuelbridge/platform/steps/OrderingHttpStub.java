package com.halofuel.fuelbridge.platform.steps;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Stands in for GET /api/v1/fuel-orders/company/{id} and /provider/{id} of the order source in tests. It answers
 * the full shape of Ordering's order (eleven fields, five of which IAM ignores) so the tests prove that only the
 * fields IAM needs are read. It can also answer a fixed status and body, and it keeps the last Authorization
 * header so a test can check the service token.
 */
public class OrderingHttpStub implements AutoCloseable {

    /** An order as the stub registered it: what the details are expected to show. */
    public record StubOrder(Long id, Double requestedQuantity, Double totalPrice, String status,
                            String deliveryAddress, LocalDate scheduledDate) {
    }

    private static final Pattern ROUTE = Pattern.compile("/api/v1/fuel-orders/(company|provider)/(\\d+)");
    private static final AtomicLong NEXT_ORDER_ID = new AtomicLong(7_000_000L);

    private final HttpServer server;
    private final Map<String, List<StubOrder>> ordersByKey = new ConcurrentHashMap<>();
    private volatile Integer forcedStatus;
    private volatile String forcedBody;
    private volatile String lastAuthorization;

    public OrderingHttpStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1/fuel-orders", this::handle);
            server.start();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            var matcher = ROUTE.matcher(exchange.getRequestURI().getPath());
            if (forcedStatus != null) {
                respond(exchange, forcedStatus, forcedBody == null ? "" : forcedBody);
                return;
            }
            if (!matcher.matches()) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            var key = matcher.group(1) + ":" + matcher.group(2);
            var orders = ordersByKey.getOrDefault(key, List.of());
            var companyId = "company".equals(matcher.group(1)) ? matcher.group(2) : "1";
            var providerId = "provider".equals(matcher.group(1)) ? matcher.group(2) : "999001";
            var json = new StringBuilder("[");
            for (int i = 0; i < orders.size(); i++) {
                var o = orders.get(i);
                if (i > 0) json.append(',');
                // Eleven fields as Ordering sends them; IAM only reads six.
                json.append("{\"id\":%d,\"requestId\":null,\"companyId\":%s,\"providerId\":%s,\"fuelProductId\":1,\"equipmentId\":null,"
                        .formatted(o.id(), companyId, providerId))
                        .append("\"requestedQuantity\":%s,\"totalPrice\":%s,\"status\":\"%s\",\"deliveryAddress\":\"%s\",\"scheduledDate\":\"%s\"}"
                                .formatted(o.requestedQuantity(), o.totalPrice(), o.status(), o.deliveryAddress(), o.scheduledDate()));
            }
            respond(exchange, 200, json.append(']').toString());
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) exchange.getResponseBody().write(bytes);
    }

    public List<StubOrder> registerBuyerOrders(Long companyId, int count) {
        return register("company:" + companyId, count, "PENDING", "Av. Entrega 456, Lima");
    }

    public List<StubOrder> registerProviderOrders(Long providerId, int count) {
        return register("provider:" + providerId, count, "CONFIRMED", "Av. Industrial 456, Lima");
    }

    private List<StubOrder> register(String key, int count, String status, String address) {
        var orders = new ArrayList<StubOrder>();
        for (int i = 0; i < count; i++) {
            orders.add(new StubOrder(NEXT_ORDER_ID.getAndIncrement(), 500.0 + i, 1500.0 + i, status, address,
                    LocalDate.now().plusDays(3 + i)));
        }
        ordersByKey.put(key, orders);
        return orders;
    }

    /** Every request is answered with this status and body, whatever the route. */
    public void respondAlwaysWith(int status, String body) {
        this.forcedStatus = status;
        this.forcedBody = body;
    }

    public String lastAuthorization() {
        return lastAuthorization;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
