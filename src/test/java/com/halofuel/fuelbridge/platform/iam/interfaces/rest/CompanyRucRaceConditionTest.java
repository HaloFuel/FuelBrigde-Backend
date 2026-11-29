package com.halofuel.fuelbridge.platform.iam.interfaces.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * @summary Pruebas de integración de la red de seguridad de unicidad del RUC ante concurrencia.
 * @remarks Simula la condición de carrera sin hilos: un spy sobre el repositorio de dominio hace que la
 * comprobación previa responda "libre" aunque la empresa ya exista de verdad en la base, de modo que el
 * guardado real choca con la restricción única real. Verifica que la respuesta es el mismo 409 que da la
 * comprobación previa y que no se filtra nada del motor de base de datos, ni en ese caso ni en un fallo
 * de otra naturaleza (nombre nulo), que debe seguir siendo un error genérico y no un conflicto de RUC.
 * @author HaloFuel
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyRucRaceConditionTest {

    // RUC ranges not used by any feature or step, so the shared H2 database is not disturbed.
    private static final String BUYER_RUC = "20880000301";
    private static final String BUYER_PUT_RUC = "20880000302";
    private static final String PROVIDER_RUC = "20880000401";
    private static final String PROVIDER_PUT_RUC = "20880000402";
    private static final String BUYER_NULL_NAME_RUC = "20880000303";
    private static final String PROVIDER_NULL_NAME_RUC = "20880000403";
    private static final String BUYER_PUT_NULL_NAME_RUC = "20880000305";
    private static final String PROVIDER_PUT_NULL_NAME_RUC = "20880000405";

    private static final List<String> FORBIDDEN_IN_RESPONSES = List.of(
            "sql", "constraint", "insert into", "index", "buyer_companies", "provider_companies",
            "jdbc", "hibernate", "h2", "exception", "org.springframework", "could not execute");

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoSpyBean
    private BuyerCompanyRepository buyerCompanies;

    @MockitoSpyBean
    private ProviderCompanyRepository providerCompanies;

    @Test
    void buyerRegistrationThatLosesTheRaceAnswersTheSame409AsTheCheck() throws Exception {
        register("/api/v1/buyer-companies", Map.of("name", "Primera SAC", "ruc", BUYER_RUC), 201);
        var byCheck = register("/api/v1/buyer-companies", Map.of("name", "Segunda SAC", "ruc", BUYER_RUC), 409);

        // Fault injection: the check says the RUC is free while it is not, as if a concurrent request took it.
        doReturn(false).when(buyerCompanies).existsByRuc(BUYER_RUC);
        var byConstraint = register("/api/v1/buyer-companies", Map.of("name", "Tercera SAC", "ruc", BUYER_RUC), 409);

        assertThat(byConstraint).isEqualTo(byCheck);
        assertThat(json(byConstraint).get("code").asText()).isEqualTo("BUYERCOMPANY_CONFLICT");
        assertThat(json(byConstraint).get("details").asText()).isEqualTo("RUC " + BUYER_RUC + " is already registered");
        assertNoDatabaseDetails(byConstraint);
        // Two saves reached the database: the first registration and the one stopped by the constraint,
        // so the 409 above did come from the safety net and not from the check.
        verify(buyerCompanies, times(2)).save(any());
        assertThat(buyerCompanies.findAll().stream().filter(c -> BUYER_RUC.equals(c.getRuc())).count()).isEqualTo(1);
    }

    @Test
    void providerRegistrationThatLosesTheRaceAnswersTheSame409AsTheCheck() throws Exception {
        register("/api/v1/provider-companies", Map.of("name", "Primera SAC", "ruc", PROVIDER_RUC), 201);
        var byCheck = register("/api/v1/provider-companies", Map.of("name", "Segunda SAC", "ruc", PROVIDER_RUC), 409);

        doReturn(false).when(providerCompanies).existsByRuc(PROVIDER_RUC);
        var byConstraint = register("/api/v1/provider-companies", Map.of("name", "Tercera SAC", "ruc", PROVIDER_RUC), 409);

        assertThat(byConstraint).isEqualTo(byCheck);
        assertThat(json(byConstraint).get("code").asText()).isEqualTo("PROVIDERCOMPANY_CONFLICT");
        assertThat(json(byConstraint).get("details").asText()).isEqualTo("RUC " + PROVIDER_RUC + " is already registered");
        assertNoDatabaseDetails(byConstraint);
        verify(providerCompanies, times(2)).save(any());
        assertThat(providerCompanies.findAll().stream().filter(c -> PROVIDER_RUC.equals(c.getRuc())).count()).isEqualTo(1);
    }

    @Test
    void buyerUpdateThatLosesTheRaceAnswersTheSame409AsTheCheck() throws Exception {
        register("/api/v1/buyer-companies", Map.of("name", "Dueña SAC", "ruc", BUYER_PUT_RUC), 201);
        var other = json(register("/api/v1/buyer-companies", Map.of("name", "Otra SAC", "ruc", "20880000304"), 201));
        var path = "/api/v1/buyer-companies/" + other.get("id").asLong();
        var byCheck = update(path, Map.of("name", "Otra SAC", "ruc", BUYER_PUT_RUC), 409);

        doReturn(false).when(buyerCompanies).existsByRucAndIdNot(BUYER_PUT_RUC, other.get("id").asLong());
        var byConstraint = update(path, Map.of("name", "Otra SAC", "ruc", BUYER_PUT_RUC), 409);

        assertThat(byConstraint).isEqualTo(byCheck);
        assertNoDatabaseDetails(byConstraint);
    }

    @Test
    void providerUpdateThatLosesTheRaceAnswersTheSame409AsTheCheck() throws Exception {
        register("/api/v1/provider-companies", Map.of("name", "Dueña SAC", "ruc", PROVIDER_PUT_RUC), 201);
        var other = json(register("/api/v1/provider-companies", Map.of("name", "Otra SAC", "ruc", "20880000404"), 201));
        var path = "/api/v1/provider-companies/" + other.get("id").asLong();
        var byCheck = update(path, Map.of("name", "Otra SAC", "ruc", PROVIDER_PUT_RUC), 409);

        doReturn(false).when(providerCompanies).existsByRucAndIdNot(PROVIDER_PUT_RUC, other.get("id").asLong());
        var byConstraint = update(path, Map.of("name", "Otra SAC", "ruc", PROVIDER_PUT_RUC), 409);

        assertThat(byConstraint).isEqualTo(byCheck);
        assertNoDatabaseDetails(byConstraint);
    }

    @Test
    void aNonUniqueFailureIsAGenericErrorAndNeverAFalseRucConflict() throws Exception {
        // No name: a NOT NULL violation raises the same exception type as a unique violation.
        var buyer = register("/api/v1/buyer-companies", Map.of("ruc", BUYER_NULL_NAME_RUC), 500);
        var provider = register("/api/v1/provider-companies", Map.of("ruc", PROVIDER_NULL_NAME_RUC), 500);

        assertThat(json(buyer).get("code").asText()).isEqualTo("UNEXPECTED_ERROR");
        assertThat(json(buyer).get("details").asText()).isEqualTo("The buyer company could not be registered");
        assertThat(json(provider).get("code").asText()).isEqualTo("UNEXPECTED_ERROR");
        assertThat(json(provider).get("details").asText()).isEqualTo("The provider company could not be registered");
        assertNoDatabaseDetails(buyer);
        assertNoDatabaseDetails(provider);
    }

    @Test
    void anUpdateWithoutNameIsAGenericErrorThatDoesNotLeakTheExceptionText() throws Exception {
        // A PUT replaces the whole record and the name is required: the database raises a NOT NULL violation.
        var buyer = json(register("/api/v1/buyer-companies", Map.of("name", "Con Nombre SAC", "ruc", BUYER_PUT_NULL_NAME_RUC), 201));
        var provider = json(register("/api/v1/provider-companies", Map.of("name", "Con Nombre SAC", "ruc", PROVIDER_PUT_NULL_NAME_RUC), 201));

        var buyerBody = update("/api/v1/buyer-companies/" + buyer.get("id").asLong(), Map.of("ruc", BUYER_PUT_NULL_NAME_RUC), 500);
        var providerBody = update("/api/v1/provider-companies/" + provider.get("id").asLong(), Map.of("ruc", PROVIDER_PUT_NULL_NAME_RUC), 500);

        assertThat(json(buyerBody).get("code").asText()).isEqualTo("UNEXPECTED_ERROR");
        assertThat(json(buyerBody).get("message").asText()).isEqualTo("Unexpected error in BuyerCompanyCommandService");
        assertThat(json(buyerBody).get("details").asText()).isEqualTo("The buyer company could not be updated");
        assertThat(json(providerBody).get("message").asText()).isEqualTo("Unexpected error in ProviderCompanyCommandService");
        assertThat(json(providerBody).get("details").asText()).isEqualTo("The provider company could not be updated");
        assertNoDatabaseDetails(buyerBody);
        assertNoDatabaseDetails(providerBody);
    }

    /** Registers (public endpoint, no credentials) and returns the response body, asserting the status. */
    private String register(String path, Map<String, Object> body, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post(path).contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString())
                .isEqualTo(expectedStatus);
        return result.getResponse().getContentAsString();
    }

    private String update(String path, Map<String, Object> body, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(put(path).with(user("operator")).contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString())
                .isEqualTo(expectedStatus);
        return result.getResponse().getContentAsString();
    }

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
    }

    private static void assertNoDatabaseDetails(String body) {
        var lower = body.toLowerCase();
        for (var forbidden : FORBIDDEN_IN_RESPONSES) {
            assertThat(lower).as("the response leaks \"%s\": %s", forbidden, body).doesNotContain(forbidden);
        }
    }
}
