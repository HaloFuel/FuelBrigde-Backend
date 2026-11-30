package com.halofuel.fuelbridge.platform.iam.interfaces.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * @summary Prueba de integración del detalle de empresa cuando el servicio de pedidos no responde.
 * @remarks La URL de pedidos apunta a un puerto cerrado: la conexión es rechazada. El detalle debe responder 200
 * con los datos de la empresa, pedidos vacíos y ordersAvailable=false, para que se distinga de una empresa sin
 * pedidos, en lugar de caerse por un colaborador secundario.
 * @author HaloFuel
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "ordering.service.url=http://127.0.0.1:1")
class CompanyDetailsWithoutOrderingTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BuyerCompanyRepository buyers;

    @Autowired
    private ProviderCompanyRepository providers;

    @Test
    void buyerDetailsStillAnswerWhenOrderingIsDown() throws Exception {
        var company = buyers.save(new BuyerCompany(new CreateBuyerCompanyCommand(
                "Sin Pedidos Disponibles SAC", "20880000601", "LOGISTICS", null, null, null)));

        var result = mockMvc.perform(get("/api/v1/buyer-companies/{id}/details", company.getId()).with(user("operator")))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("name").asText()).isEqualTo("Sin Pedidos Disponibles SAC");
        assertThat(json.get("orders")).isEmpty();
        assertThat(json.get("ordersAvailable").asBoolean()).isFalse();
    }

    @Test
    void providerDetailsStillAnswerWhenOrderingIsDown() throws Exception {
        var company = providers.save(new ProviderCompany(new CreateProviderCompanyCommand(
                "Proveedora Sin Pedidos SAC", "20880000701", 4.0, null, null, List.of("DIESEL"), null)));

        var result = mockMvc.perform(get("/api/v1/provider-companies/{id}/details", company.getId()).with(user("operator")))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("name").asText()).isEqualTo("Proveedora Sin Pedidos SAC");
        assertThat(json.get("orders")).isEmpty();
        assertThat(json.get("ordersAvailable").asBoolean()).isFalse();
    }
}
