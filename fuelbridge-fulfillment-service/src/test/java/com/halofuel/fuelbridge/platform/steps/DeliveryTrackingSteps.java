package com.halofuel.fuelbridge.platform.steps;

import com.halofuel.fuelbridge.platform.fulfillment.domain.model.aggregates.Delivery;
import com.halofuel.fuelbridge.platform.fulfillment.domain.model.commands.CreateDeliveryCommand;
import com.halofuel.fuelbridge.platform.fulfillment.domain.repositories.DeliveryRepository;
import com.halofuel.fuelbridge.platform.fulfillment.infrastructure.security.tokens.jwt.BearerTokenService;
import com.jayway.jsonpath.JsonPath;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Steps for delivery-tracking.feature (T10.06): covers TS-17 Scenario 4, registering a
 * failed delivery with its reason, and TS-17 Scenario 5, looking up deliveries (all,
 * by id, by provider and by order). Deliveries are prepared directly in the repository
 * and referred to by their order id; the requests go through the secured REST API with
 * a JWT signed like the ones issued by Identity &amp; Access.
 */
public class DeliveryTrackingSteps {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BearerTokenService tokenService;

    @Autowired
    private DeliveryRepository deliveryRepository;

    private final Map<Long, Long> deliveryIdByOrder = new HashMap<>();

    private int lastStatus;
    private String lastBody;

    // ---------- fixtures ----------

    @Given("provider {long} has a dispatched delivery for order {long}")
    public void providerHasADispatchedDelivery(long providerId, long orderId) {
        var delivery = newDelivery(providerId, orderId);
        delivery.dispatch();
        deliveryIdByOrder.put(orderId, deliveryRepository.save(delivery).getId());
    }

    @Given("provider {long} has a scheduled delivery for order {long}")
    public void providerHasAScheduledDelivery(long providerId, long orderId) {
        deliveryIdByOrder.put(orderId, deliveryRepository.save(newDelivery(providerId, orderId)).getId());
    }

    // ---------- TS-17 Scenario 4: failed delivery ----------

    @When("the provider reports that the delivery for order {long} failed because {string}")
    public void theProviderReportsThatTheDeliveryForOrderFailed(long orderId, String reason) throws Exception {
        fail(deliveryIdOf(orderId), reason);
    }

    @When("the provider reports that delivery {long} failed because {string}")
    public void theProviderReportsThatDeliveryFailed(long deliveryId, String reason) throws Exception {
        fail(deliveryId, reason);
    }

    // ---------- TS-17 Scenario 5: queries ----------

    @When("all deliveries are requested")
    public void allDeliveriesAreRequested() throws Exception {
        perform(get("/api/v1/deliveries"));
    }

    @When("the delivery for order {long} is requested by its id")
    public void theDeliveryForOrderIsRequestedByItsId(long orderId) throws Exception {
        perform(get("/api/v1/deliveries/{deliveryId}", deliveryIdOf(orderId)));
    }

    @When("delivery {long} is requested by its id")
    public void deliveryIsRequestedByItsId(long deliveryId) throws Exception {
        perform(get("/api/v1/deliveries/{deliveryId}", deliveryId));
    }

    @When("the deliveries of provider {long} are requested")
    public void theDeliveriesOfProviderAreRequested(long providerId) throws Exception {
        perform(get("/api/v1/deliveries/provider/{providerId}", providerId));
    }

    @When("the delivery of order {long} is requested")
    public void theDeliveryOfOrderIsRequested(long orderId) throws Exception {
        perform(get("/api/v1/deliveries/order/{orderId}", orderId));
    }

    // ---------- assertions ----------

    @Then("the tracking response status code should be {int}")
    public void theTrackingResponseStatusCodeShouldBe(int expectedStatus) {
        assertEquals(expectedStatus, lastStatus, "Unexpected response: " + lastBody);
    }

    @Then("the returned delivery status should be {string}")
    public void theReturnedDeliveryStatusShouldBe(String expectedStatus) {
        assertEquals(expectedStatus, JsonPath.read(lastBody, "$.status"));
    }

    @Then("the returned delivery notes should be {string}")
    public void theReturnedDeliveryNotesShouldBe(String expectedNotes) {
        assertEquals(expectedNotes, JsonPath.read(lastBody, "$.notes"));
    }

    @Then("the returned delivery should be for order {long}")
    public void theReturnedDeliveryShouldBeForOrder(long expectedOrderId) {
        assertEquals(expectedOrderId, ((Number) JsonPath.read(lastBody, "$.orderId")).longValue());
        assertEquals(deliveryIdOf(expectedOrderId), ((Number) JsonPath.read(lastBody, "$.id")).longValue());
    }

    @Then("the returned delivery should belong to provider {long}")
    public void theReturnedDeliveryShouldBelongToProvider(long expectedProviderId) {
        assertEquals(expectedProviderId, ((Number) JsonPath.read(lastBody, "$.providerId")).longValue());
    }

    @Then("the returned deliveries should be for orders {string}")
    public void theReturnedDeliveriesShouldBeForOrders(String expectedOrders) {
        List<Object> orderIds = JsonPath.read(lastBody, "$[*].orderId");
        Set<Long> actual = orderIds.stream()
                .map(id -> ((Number) id).longValue())
                .collect(Collectors.toSet());
        Set<Long> expected = Arrays.stream(expectedOrders.split(","))
                .map(String::trim)
                .map(Long::valueOf)
                .collect(Collectors.toSet());
        assertEquals(expected, actual);
        assertEquals(expected.size(), orderIds.size(), "Each order should appear only once: " + lastBody);
    }

    @Then("the stored delivery for order {long} should be {string} with the reason {string}")
    public void theStoredDeliveryShouldBeWithTheReason(long orderId, String expectedStatus, String expectedReason) {
        var stored = deliveryRepository.findById(deliveryIdOf(orderId)).orElseThrow();
        assertEquals(expectedStatus, stored.getStatus().name());
        assertEquals(expectedReason, stored.getNotes());
    }

    // ---------- helpers ----------

    private Delivery newDelivery(long providerId, long orderId) {
        return new Delivery(new CreateDeliveryCommand(orderId, providerId, 800L + orderId % 100,
                900L + orderId % 100, LocalDate.now().plusDays(1).toString(),
                "Entrega programada para la obra."));
    }

    private void fail(Long deliveryId, String reason) throws Exception {
        perform(post("/api/v1/deliveries/{deliveryId}/fail", deliveryId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"" + reason + "\"}"));
    }

    private Long deliveryIdOf(long orderId) {
        var deliveryId = deliveryIdByOrder.get(orderId);
        assertNotNull(deliveryId, "No delivery was prepared for order " + orderId);
        return deliveryId;
    }

    private void perform(MockHttpServletRequestBuilder request) throws Exception {
        var bearerToken = "Bearer " + tokenService.generateToken("provider.andina");
        var response = mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andReturn().getResponse();
        lastStatus = response.getStatus();
        lastBody = response.getContentAsString();
    }
}
