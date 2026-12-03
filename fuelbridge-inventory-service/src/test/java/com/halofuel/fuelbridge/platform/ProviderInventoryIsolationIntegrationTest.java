package com.halofuel.fuelbridge.platform;

import com.halofuel.fuelbridge.platform.inventory.infrastructure.persistence.jpa.repositories.FuelProductPersistenceRepository;
import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Real HTTP, Spring Security and H2: ownership is tested through signed JWTs, never mocked principals. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ProviderInventoryIsolationIntegrationTest {
    private static final String ROOT = "/api/v1/fuel-products";
    private static final String SECRET = "test-secret-for-service-jwt-validation-at-least-64-bytes-long!!!!!!";
    private static final long A = 202;
    private static final long B = 303;

    @LocalServerPort private int port;
    @Autowired private FuelProductPersistenceRepository repository;
    private RestClient providerA;
    private RestClient providerB;
    private RestClient buyer;
    private long activeA;
    private long inactiveA;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        providerA = provider("a-one@example.test", A);
        providerB = provider("b-one@example.test", B);
        buyer = client(jwt("buyer@example.test", List.of("ROLE_BUYER"), null, 77L));
        activeA = id(create(providerA, product("A active", true)));
        inactiveA = id(create(providerA, product("A inactive", false)));
    }

    @Test
    void newProviderHasEmptyInventoryDespiteAnotherProvidersProducts() {
        assertEquals(0, list(providerB, ROOT + "/mine").length);
        assertEquals(2, list(providerA, ROOT + "/mine").length);
        // Client-supplied selectors cannot override the authenticated tenant.
        assertEquals(0, list(providerB, ROOT + "/mine?providerId=" + A + "&companyId=" + A).length);
    }

    @Test
    void providersSeeOnlyTheirOwnActiveAndInactiveAdministrativeProducts() {
        long ownB = id(create(providerB, product("B active", true)));
        for (Map<?, ?> row : list(providerA, ROOT + "/mine")) {
            assertEquals(A, ((Number) row.get("providerId")).longValue());
        }
        var bRows = list(providerB, ROOT + "/mine");
        assertEquals(1, bRows.length);
        assertEquals(ownB, id(bRows[0]));
        assertEquals(B, ((Number) bRows[0].get("providerId")).longValue());
        assertEquals(false, providerA.get().uri(ROOT + "/mine/" + inactiveA)
                .retrieve().body(Map.class).get("active"));
    }

    @Test
    void twoDifferentUsersOfTheSameProviderShareInventoryAndCanManageIt() {
        var colleague = provider("a-two@example.test", A);
        assertEquals(2, list(colleague, ROOT + "/mine").length);
        var updated = colleague.post().uri(ROOT + "/" + activeA + "/update-stock")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("newStock", 750))
                .retrieve().body(Map.class);
        assertEquals(750.0, ((Number) updated.get("availableStock")).doubleValue());
        assertEquals(750.0, ((Number) providerA.get().uri(ROOT + "/mine/" + activeA)
                .retrieve().body(Map.class).get("availableStock")).doubleValue());
        assertEquals(HttpStatus.NO_CONTENT, colleague.delete().uri(ROOT + "/" + inactiveA)
                .retrieve().toBodilessEntity().getStatusCode());
    }

    @Test
    void buyerCatalogIncludesActiveProductsAcrossProvidersWithoutAdministrativePermission() {
        long activeB = id(create(providerB, product("B active", true)));
        create(providerB, product("B inactive", false));
        assertEquals(2, list(buyer, ROOT).length);
        for (Map<?, ?> row : list(buyer, ROOT)) assertEquals(true, row.get("active"));
        assertEquals(1, list(buyer, ROOT + "/provider/" + A).length);
        assertEquals(1, list(buyer, ROOT + "/provider/" + B).length);
        assertEquals(activeB, id(buyer.get().uri(ROOT + "/" + activeB).retrieve().body(Map.class)));
        // The existing general endpoint is the commercial catalog for providers too.
        assertEquals(2, list(providerB, ROOT).length);
        assertStatus(HttpStatus.NOT_FOUND, buyer, "GET", ROOT + "/" + inactiveA, null);
        assertStatus(HttpStatus.NOT_FOUND, providerB, "GET", ROOT + "/" + inactiveA, null);
        assertStatus(HttpStatus.NOT_FOUND, providerA, "GET", ROOT + "/" + inactiveA, null);
    }

    @Test
    void administrativeLookupDoesNotExposeOtherProvidersProductsById() {
        assertStatus(HttpStatus.NOT_FOUND, providerB, "GET", ROOT + "/mine/" + activeA, null);
        assertStatus(HttpStatus.NOT_FOUND, providerB, "GET", ROOT + "/mine/" + inactiveA, null);
        assertStatus(HttpStatus.NOT_FOUND, providerA, "GET", ROOT + "/mine/99999999", null);
        // Active product details remain intentionally available in the commercial catalog.
        assertEquals(activeA, id(providerB.get().uri(ROOT + "/" + activeA).retrieve().body(Map.class)));
    }

    @Test
    void providerCannotUpdateRestockOrDeleteAnotherProvidersProduct() {
        for (long productId : new long[] {activeA, inactiveA}) {
            assertStatus(HttpStatus.FORBIDDEN, providerB, "PUT", ROOT + "/" + productId, product("stolen", true));
            assertStatus(HttpStatus.FORBIDDEN, providerB, "POST", ROOT + "/" + productId + "/update-stock", Map.of("newStock", 0));
            assertStatus(HttpStatus.FORBIDDEN, providerB, "DELETE", ROOT + "/" + productId, null);
            var stored = repository.findById(productId).orElseThrow();
            assertEquals(A, stored.getProviderId());
            assertEquals(1000.0, stored.getAvailableStock());
            assertTrue(stored.getName().startsWith("A "));
        }
    }

    @Test
    void creationDerivesOwnerFromJwtAndRejectsConflictingClientOwner() {
        var withoutOwner = create(providerB, product("B derived", true));
        assertEquals(B, ((Number) withoutOwner.get("providerId")).longValue());
        var compatible = product("B explicit", true);
        compatible.put("providerId", B);
        assertEquals(B, ((Number) create(providerB, compatible).get("providerId")).longValue());
        var forged = product("Forged", true);
        forged.put("providerId", A);
        assertStatus(HttpStatus.FORBIDDEN, providerB, "POST", ROOT, forged);
        assertEquals(2, list(providerB, ROOT + "/mine").length);
        assertEquals(2, list(providerA, ROOT + "/mine").length);
    }

    @Test
    void updateCannotTransferProductOwnership() {
        var body = product("A renamed", true);
        body.put("providerId", B);
        providerA.put().uri(ROOT + "/" + activeA).contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().toBodilessEntity();
        assertEquals(A, repository.findById(activeA).orElseThrow().getProviderId());
        assertEquals(0, list(providerB, ROOT + "/mine").length);
    }

    @Test
    void buyerCannotReadAdministrativeInventoryOrPerformAnyMutation() {
        assertAllAdministrativeOperationsDenied(buyer, HttpStatus.FORBIDDEN);
    }

    @Test
    void providerClaimWithoutProviderRoleDoesNotGrantAdministrativeAccess() {
        var inconsistentBuyer = client(jwt("buyer@example.test", List.of("ROLE_BUYER"), A, 77L));
        assertAllAdministrativeOperationsDenied(inconsistentBuyer, HttpStatus.FORBIDDEN);
    }

    @Test
    void providerRoleRequiresPositiveProviderCompanyClaimEvenIfCompanyIdMatches() {
        for (Long providerId : new Long[] {null, 0L, -1L}) {
            var unbound = client(jwt("unbound@example.test", List.of("ROLE_PROVIDER"), providerId, A));
            assertAllAdministrativeOperationsDenied(unbound, HttpStatus.FORBIDDEN);
        }
    }

    @Test
    void unauthenticatedRequestsCannotReadCatalogInventoryOrChangeProducts() {
        var anonymous = client(null);
        assertAllAdministrativeOperationsDenied(anonymous, HttpStatus.UNAUTHORIZED);
        assertStatus(HttpStatus.UNAUTHORIZED, anonymous, "GET", ROOT, null);
        assertStatus(HttpStatus.UNAUTHORIZED, anonymous, "GET", ROOT + "/" + activeA, null);
        assertStatus(HttpStatus.UNAUTHORIZED, anonymous, "GET", ROOT + "/provider/" + A, null);
    }

    @Test
    void onlyFulfillmentServiceCanReserveOrReleaseStock() {
        var otherService = client(new ServiceTokenIssuer(SECRET).issueFor("fuelbridge-ordering-service"));
        for (var unauthorized : List.of(providerA, providerB, buyer, otherService)) {
            assertStatus(HttpStatus.FORBIDDEN, unauthorized, "POST", ROOT + "/" + activeA + "/stock-reservations", Map.of("quantity", 20));
            assertStatus(HttpStatus.FORBIDDEN, unauthorized, "POST", ROOT + "/" + activeA + "/stock-releases", Map.of("quantity", 20));
        }
        var fulfillment = client(new ServiceTokenIssuer(SECRET).issueFor("fuelbridge-fulfillment-service"));
        var reserved = fulfillment.post().uri(ROOT + "/" + activeA + "/stock-reservations")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("quantity", 200))
                .retrieve().body(Map.class);
        assertEquals(800.0, ((Number) reserved.get("availableStock")).doubleValue());
        fulfillment.post().uri(ROOT + "/" + activeA + "/stock-releases")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("quantity", 200))
                .retrieve().toBodilessEntity();
        assertEquals(1000.0, repository.findById(activeA).orElseThrow().getAvailableStock());
    }

    @Test
    void orderingServiceCanStillResolveActiveCatalogProduct() {
        var ordering = client(new ServiceTokenIssuer(SECRET).issueFor("fuelbridge-ordering-service"));
        assertEquals(activeA, id(ordering.get().uri(ROOT + "/" + activeA).retrieve().body(Map.class)));
        assertStatus(HttpStatus.NOT_FOUND, ordering, "GET", ROOT + "/" + inactiveA, null);
        assertStatus(HttpStatus.FORBIDDEN, ordering, "GET", ROOT + "/mine", null);
    }

    private void assertAllAdministrativeOperationsDenied(RestClient client, HttpStatus status) {
        assertStatus(status, client, "GET", ROOT + "/mine", null);
        assertStatus(status, client, "GET", ROOT + "/mine/" + activeA, null);
        assertStatus(status, client, "POST", ROOT, product("Forbidden", true));
        assertStatus(status, client, "PUT", ROOT + "/" + activeA, product("Forbidden", true));
        assertStatus(status, client, "DELETE", ROOT + "/" + activeA, null);
        assertStatus(status, client, "POST", ROOT + "/" + activeA + "/update-stock", Map.of("newStock", 0));
        assertStatus(status, client, "POST", ROOT + "/" + activeA + "/stock-reservations", Map.of("quantity", 1));
        assertStatus(status, client, "POST", ROOT + "/" + activeA + "/stock-releases", Map.of("quantity", 1));
        assertEquals(2, repository.count());
        assertEquals(1000.0, repository.findById(activeA).orElseThrow().getAvailableStock());
    }

    private static void assertStatus(HttpStatus expected, RestClient client, String method, String path, Object body) {
        var request = client.method(org.springframework.http.HttpMethod.valueOf(method)).uri(path);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).body(body);
        var failure = assertThrows(RestClientResponseException.class, () -> request.retrieve().toBodilessEntity());
        assertEquals(expected, failure.getStatusCode(), method + " " + path);
    }

    private RestClient provider(String username, long providerId) {
        return client(jwt(username, List.of("ROLE_PROVIDER"), providerId, null));
    }

    private RestClient client(String jwt) {
        var builder = RestClient.builder().baseUrl("http://127.0.0.1:" + port);
        if (jwt != null) builder.defaultHeader("Authorization", "Bearer " + jwt);
        return builder.build();
    }

    private static String jwt(String username, List<String> roles, Long providerId, Long companyId) {
        var token = Jwts.builder().subject(username).claim("roles", roles)
                .expiration(new Date(System.currentTimeMillis() + 60000));
        if (providerId != null) token.claim("providerId", providerId);
        if (companyId != null) token.claim("companyId", companyId);
        return token.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private static Map<String, Object> product(String name, boolean active) {
        var body = new LinkedHashMap<String, Object>();
        body.put("name", name);
        body.put("fuelType", "DIESEL");
        body.put("pricePerUnit", 16.5);
        body.put("unit", "GAL");
        body.put("availableStock", 1000);
        body.put("capacity", 20000);
        body.put("active", active);
        return body;
    }

    private static Map<?, ?> create(RestClient client, Map<String, Object> body) {
        var response = client.post().uri(ROOT).contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().toEntity(Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        return response.getBody();
    }

    private static Map<?, ?>[] list(RestClient client, String path) {
        return client.get().uri(path).retrieve().body(Map[].class);
    }

    private static long id(Map<?, ?> product) {
        return ((Number) product.get("id")).longValue();
    }
}
