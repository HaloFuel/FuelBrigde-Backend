package com.halofuel.fuelbridge.platform.iam.infrastructure.http;

import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderHistory;
import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import com.halofuel.fuelbridge.platform.steps.OrderingHttpStub;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @summary Pruebas del adaptador HTTP del historial de pedidos contra un stub HTTP real.
 * @remarks Verifica que lee solo los seis campos que IAM necesita aunque Ordering responda once, que se
 * autentica con un token de servicio válido (firmado con el secreto compartido y con el sujeto reservado), y que
 * cualquier fallo (5xx, 4xx, cuerpo ilegible, conexión rechazada) se responde como historial no disponible en
 * lugar de lanzar una excepción, para que el detalle de la empresa no se caiga por Ordering.
 * @author HaloFuel
 */
class OrderingServiceCompanyOrderHistoryTest {

    private static final String SECRET = "test-secret-with-at-least-32-bytes-of-length-for-hs256!!";

    private OrderingHttpStub stub;
    private OrderingServiceCompanyOrderHistory history;

    @BeforeEach
    void setUp() {
        stub = new OrderingHttpStub();
        history = new OrderingServiceCompanyOrderHistory(new ServiceTokenIssuer(SECRET), stub.baseUrl());
    }

    @AfterEach
    void tearDown() {
        stub.close();
    }

    @Test
    void readsTheSixFieldsOfEveryBuyerOrder() {
        var registered = stub.registerBuyerOrders(41L, 2);

        var result = history.findByBuyerCompany(41L);

        assertThat(result.available()).isTrue();
        assertThat(result.orders()).hasSize(2);
        for (int i = 0; i < 2; i++) {
            var shown = result.orders().get(i);
            var expected = registered.get(i);
            assertThat(shown.id()).isEqualTo(expected.id());
            assertThat(shown.requestedQuantity()).isEqualTo(expected.requestedQuantity());
            assertThat(shown.totalPrice()).isEqualTo(expected.totalPrice());
            assertThat(shown.status()).isEqualTo(expected.status());
            assertThat(shown.deliveryAddress()).isEqualTo(expected.deliveryAddress());
            assertThat(shown.scheduledDate()).isEqualTo(expected.scheduledDate());
        }
    }

    @Test
    void readsTheProviderOrdersFromTheProviderRoute() {
        stub.registerProviderOrders(52L, 1);

        var result = history.findByProviderCompany(52L);

        assertThat(result.available()).isTrue();
        assertThat(result.orders()).singleElement().satisfies(o -> assertThat(o.status()).isEqualTo("CONFIRMED"));
        assertThat(history.findByBuyerCompany(52L).orders()).as("buyer route must not return provider orders").isEmpty();
    }

    @Test
    void aCompanyWithoutOrdersIsAvailableAndEmpty() {
        var result = history.findByBuyerCompany(999L);

        assertThat(result.available()).isTrue();
        assertThat(result.orders()).isEmpty();
    }

    @Test
    void aStatusUnknownToIamPassesThroughAsText() {
        stub.respondAlwaysWith(200, "[{\"id\":1,\"status\":\"SOME_FUTURE_STATUS\",\"unknownField\":true}]");

        var result = history.findByBuyerCompany(1L);

        assertThat(result.available()).isTrue();
        assertThat(result.orders()).singleElement().satisfies(o -> assertThat(o.status()).isEqualTo("SOME_FUTURE_STATUS"));
    }

    @Test
    void authenticatesWithAValidServiceToken() {
        history.findByBuyerCompany(1L);

        var authorization = stub.lastAuthorization();
        assertThat(authorization).startsWith("Bearer ");
        var claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).build()
                .parseSignedClaims(authorization.substring("Bearer ".length())).getPayload();
        assertThat(claims.getSubject()).isEqualTo("fuelbridge-iam-service");
        assertThat(claims.getExpiration()).isNotNull();
    }

    @Test
    void aServerErrorIsAnUnavailableHistoryAndNotAnException() {
        stub.respondAlwaysWith(503, "{\"code\":\"UNEXPECTED_ERROR\"}");

        assertThat(history.findByBuyerCompany(1L)).isEqualTo(OrderHistory.unavailable());
        assertThat(history.findByProviderCompany(1L)).isEqualTo(OrderHistory.unavailable());
    }

    @Test
    void aRefusedTokenIsAnUnavailableHistory() {
        stub.respondAlwaysWith(401, "");

        assertThat(history.findByBuyerCompany(1L).available()).isFalse();
    }

    @Test
    void anUnreadableBodyIsAnUnavailableHistory() {
        stub.respondAlwaysWith(200, "this is not json");

        assertThat(history.findByBuyerCompany(1L).available()).isFalse();
    }

    @Test
    void aRefusedConnectionIsAnUnavailableHistory() {
        stub.close();

        assertThat(history.findByBuyerCompany(1L)).isEqualTo(OrderHistory.unavailable());
    }
}
