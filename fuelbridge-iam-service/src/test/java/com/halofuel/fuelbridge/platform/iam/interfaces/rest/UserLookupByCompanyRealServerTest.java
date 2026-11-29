package com.halofuel.fuelbridge.platform.iam.interfaces.rest;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;
import com.halofuel.fuelbridge.platform.shared.infrastructure.security.ServiceTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

/**
 * @summary Prueba con servidor real de la regla de autorización de GET /api/v1/users/company/{companyId}.
 * @remarks El endpoint solo acepta tokens de servicio (ROLE_SERVICE). Un usuario autenticado sin esa authority
 * debería recibir semánticamente 403, pero un servidor real responde 401: la denegación se despacha a /error y
 * ese despacho vuelve a pasar por la cadena de seguridad sin autenticar (el filtro Bearer no filtra despachos de
 * error), con lo que anyRequest().authenticated() lo convierte en 401. MockMvc no tiene despacho de error y
 * muestra 403, de modo que solo un servidor real ve el código verdadero. Esta prueba afirma el comportamiento
 * real, para que los escenarios de MockMvc no den un verde falso. Si algún día se corrige el despacho a /error,
 * el 401 de un usuario pasará a 403 y esta prueba debe actualizarse a 403.
 * @author HaloFuel
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class UserLookupByCompanyRealServerTest {

    private static final Long COMPANY_ID = 880401L;
    private static final String USERNAME = "realserver.lookup";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BearerTokenService bearerTokenService;

    @Autowired
    private ServiceTokenIssuer serviceTokenIssuer;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void onlyAServiceTokenCanLookUpTheUserOfACompany() throws Exception {
        var buyerRole = roleRepository.findByName(Roles.ROLE_BUYER).orElseThrow();
        userRepository.save(new User(USERNAME, "encoded-password", List.of(buyerRole), COMPANY_ID, null));
        var userToken = bearerTokenService.generateToken(USERNAME);
        var serviceToken = serviceTokenIssuer.issueFor("fuelbridge-ordering-service");

        var withUserToken = get(COMPANY_ID, userToken);
        var withServiceToken = get(COMPANY_ID, serviceToken);
        var withoutToken = get(COMPANY_ID, null);
        var unknownCompany = get(999_999_999L, serviceToken);

        assertSoftly(softly -> {
            // Semantically a 403, but a real server answers 401 (see the class comment).
            softly.assertThat(withUserToken.statusCode()).as("user token").isEqualTo(401);
            softly.assertThat(withUserToken.body()).as("user token reveals nothing").doesNotContain(USERNAME);
            softly.assertThat(withServiceToken.statusCode()).as("service token").isEqualTo(200);
            softly.assertThat(withServiceToken.body()).contains("\"username\":\"" + USERNAME + "\"")
                    .contains("\"companyId\":" + COMPANY_ID);
            softly.assertThat(withoutToken.statusCode()).as("no token").isEqualTo(401);
            softly.assertThat(unknownCompany.statusCode()).as("service token, company without user").isEqualTo(404);
        });
        assertThat(withUserToken.statusCode()).isNotEqualTo(withServiceToken.statusCode());
    }

    private HttpResponse<String> get(Long companyId, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/users/company/" + companyId));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
