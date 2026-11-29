package com.halofuel.fuelbridge.platform.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Steps for provider-company-management.feature (TS-09): POST, GET (list and by id) and PUT on
 * /api/v1/provider-companies. The registration is public; every other request carries a real signed JWT of
 * a persisted user, so the Bearer filter is exercised. RUCs start at 20880200001 and are written in the
 * feature, outside the ranges of the other features sharing the H2 database. Company ids are always taken
 * from the response or the repository, never assumed.
 */
public class ProviderCompanyManagementSteps {

    // static: Cucumber creates a new glue instance per scenario and username is unique in users.
    private static final AtomicLong NEXT_SUFFIX = new AtomicLong(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProviderCompanyRepository providerCompanyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BearerTokenService tokenService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Map<String, String> submitted;
    private ProviderCompany stored;
    private ProviderCompany other;
    private User operator;
    private MvcResult response;

    @Given("a stored provider company named {string} with ruc {string}")
    public void aStoredProviderCompany(String name, String ruc) {
        stored = providerCompanyRepository.save(new ProviderCompany(new CreateProviderCompanyCommand(
                name, ruc, 4.5, "Av. Nestor Gambetta 5800, Callao", "+51976543210",
                List.of("DIESEL", "GASOLINE_95"), "Suministro de combustibles para obras y flotas.")));
        assertNotNull(stored.getId());
    }

    @Given("another stored provider company named {string} with ruc {string}")
    public void anotherStoredProviderCompany(String name, String ruc) {
        other = providerCompanyRepository.save(new ProviderCompany(new CreateProviderCompanyCommand(name, ruc, 4.5, "Av. Nestor Gambetta 5800, Callao", "+51976543210", List.of("DIESEL", "GASOLINE_95"), "Suministro de combustibles para obras y flotas.")));
        assertNotNull(other.getId());
    }

    @When("a client registers a provider company with:")
    public void aClientRegistersAProviderCompany(DataTable table) throws Exception {
        submitted = table.asMaps().get(0);
        // The registration endpoint is public: no credentials are sent.
        response = mockMvc.perform(post("/api/v1/provider-companies")
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @When("the operator requests the list of provider companies")
    public void theOperatorRequestsTheList() throws Exception {
        response = mockMvc.perform(get("/api/v1/provider-companies")
                .header(HttpHeaders.AUTHORIZATION, bearer())).andReturn();
    }

    @When("the operator requests the stored provider company by id")
    public void theOperatorRequestsTheStoredProviderCompanyById() throws Exception {
        response = mockMvc.perform(get("/api/v1/provider-companies/{providerId}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())).andReturn();
    }

    @When("the operator updates the stored provider company with:")
    public void theOperatorUpdatesTheStoredProviderCompany(DataTable table) throws Exception {
        submitted = table.asMaps().get(0);
        response = mockMvc.perform(put("/api/v1/provider-companies/{providerId}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @Then("the provider company CRUD response status code should be {int}")
    public void theStatusCodeShouldBe(int expectedStatus) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("the provider company CRUD response should show the submitted data with a generated id")
    public void theResponseShouldShowTheSubmittedDataWithAGeneratedId() throws Exception {
        var json = responseJson();
        assertTrue(json.get("id").asLong() > 0, json.toString());
        assertSubmittedFieldsEqual(json);
    }

    @Then("the provider company CRUD response should show the submitted data with the stored id")
    public void theResponseShouldShowTheSubmittedDataWithTheStoredId() throws Exception {
        var json = responseJson();
        assertEquals(stored.getId(), json.get("id").asLong());
        assertSubmittedFieldsEqual(json);
    }

    @Then("the provider company CRUD response should show the stored provider company")
    public void theResponseShouldShowTheStoredProviderCompany() throws Exception {
        var json = responseJson();
        assertEquals(stored.getId(), json.get("id").asLong());
        assertEquals(stored.getName(), json.get("name").asText());
        assertEquals(stored.getRuc(), json.get("ruc").asText());
        assertEquals(stored.getRating(), json.get("rating").asDouble());
        assertEquals(stored.getAddress(), json.get("address").asText());
        assertEquals(stored.getPhone(), json.get("phone").asText());
        assertEquals(stored.getDescription(), json.get("description").asText());
        assertEquals(stored.getFuelTypesOffered(), fuelTypesOf(json));
    }

    @Then("the provider company list should contain the stored provider company {string}")
    public void theListShouldContain(String name) throws Exception {
        var json = responseJson();
        assertTrue(json.isArray(), "the provider list must be an array");
        var found = StreamSupport.stream(json.spliterator(), false)
                .anyMatch(item -> name.equals(item.get("name").asText()) && item.get("id").asLong() > 0);
        assertTrue(found, "Expected the provider list to contain \"" + name + "\" but was: " + json);
    }

    @Then("the registered provider company should be stored with the submitted data")
    public void theRegisteredProviderCompanyShouldBeStored() throws Exception {
        var id = responseJson().get("id").asLong();
        assertSubmittedFieldsEqualTo(providerCompanyRepository.findById(id).orElseThrow());
    }

    @Then("the stored provider company should hold the submitted data")
    public void theStoredProviderCompanyShouldHoldTheSubmittedData() {
        assertSubmittedFieldsEqualTo(providerCompanyRepository.findById(stored.getId()).orElseThrow());
    }

    @Then("the provider company fields {string} should be empty in the response and in storage")
    public void theFieldsShouldBeEmpty(String fieldList) throws Exception {
        var json = responseJson();
        var persisted = providerCompanyRepository.findById(stored.getId()).orElseThrow();
        for (var field : fieldList.split(",")) {
            var name = field.trim();
            assertTrue(json.get(name).isNull(), name + " should be null in the response: " + json);
            assertNull(switch (name) {
                case "rating" -> persisted.getRating();
                case "address" -> persisted.getAddress();
                case "phone" -> persisted.getPhone();
                case "description" -> persisted.getDescription();
                default -> throw new IllegalArgumentException("Unknown provider field " + name);
            }, name + " should be null in storage");
        }
    }

    @Then("the provider company should offer no fuel types in the response and in storage")
    public void theProviderShouldOfferNoFuelTypes() throws Exception {
        assertTrue(fuelTypesOf(responseJson()).isEmpty());
        assertTrue(providerCompanyRepository.findById(stored.getId()).orElseThrow().getFuelTypesOffered().isEmpty());
    }

    @Then("the provider company CRUD error should be a conflict mentioning ruc {string}")
    public void theErrorShouldBeAConflictMentioningRuc(String ruc) throws Exception {
        var json = responseJson();
        assertEquals("PROVIDERCOMPANY_CONFLICT", json.get("code").asText(), json.toString());
        assertTrue(json.get("details").asText().contains(ruc), json.toString());
    }

    @Then("the provider company CRUD error should not expose database details")
    public void theErrorShouldNotExposeDatabaseDetails() throws Exception {
        var body = response.getResponse().getContentAsString().toLowerCase();
        for (var leak : List.of("sql", "constraint", "insert into", "index", "provider_companies", "jdbc", "hibernate")) {
            assertFalse(body.contains(leak), "the error body leaks \"" + leak + "\": " + body);
        }
    }

    @Then("only one provider company should be stored with ruc {string}")
    public void onlyOneCompanyShouldBeStoredWithRuc(String ruc) {
        assertEquals(1, providerCompanyRepository.findAll().stream().filter(company -> ruc.equals(company.getRuc())).count());
    }

    @Then("the stored provider company should keep its name {string} and ruc {string}")
    public void theStoredCompanyShouldKeepItsData(String name, String ruc) {
        var persisted = providerCompanyRepository.findById(stored.getId()).orElseThrow();
        assertEquals(name, persisted.getName());
        assertEquals(ruc, persisted.getRuc());
    }

    // The RUC travels as a quoted step parameter because Cucumber trims the spaces of table cells.
    @When("a client registers a provider company named {string} with ruc {string}")
    public void aClientRegistersACompanyWithRuc(String name, String ruc) throws Exception {
        submitted = new LinkedHashMap<>();
        submitted.put("name", name);
        submitted.put("ruc", ruc);
        response = mockMvc.perform(post("/api/v1/provider-companies")
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @When("the operator updates the stored provider company changing its ruc to {string}")
    public void theOperatorChangesTheRucOfTheStoredCompany(String ruc) throws Exception {
        submitted = new LinkedHashMap<>();
        submitted.put("name", stored.getName());
        submitted.put("ruc", ruc);
        response = mockMvc.perform(put("/api/v1/provider-companies/{id}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @Then("the provider company CRUD response should show ruc {string}")
    public void theResponseShouldShowRuc(String ruc) throws Exception {
        assertEquals(ruc, responseJson().get("ruc").asText());
    }

    @Then("the registered provider company should be stored with ruc {string}")
    public void theRegisteredCompanyShouldBeStoredWithRuc(String ruc) throws Exception {
        var persisted = providerCompanyRepository.findById(responseJson().get("id").asLong()).orElseThrow();
        assertEquals(ruc, persisted.getRuc());
    }

    @Then("no provider company should be stored with a ruc containing surrounding spaces")
    public void noCompanyShouldHaveASpacePaddedRuc() {
        var padded = providerCompanyRepository.findAll().stream()
                .map(company -> company.getRuc()).filter(ruc -> ruc != null && !ruc.equals(ruc.strip())).toList();
        assertTrue(padded.isEmpty(), "space-padded RUCs stored: " + padded);
    }

    @Then("the stored provider company should keep all its original data")
    public void theStoredCompanyShouldKeepAllItsOriginalData() {
        var persisted = providerCompanyRepository.findById(stored.getId()).orElseThrow();
        assertEquals(stored.getName(), persisted.getName());
        assertEquals(stored.getRuc(), persisted.getRuc());
        assertEquals(stored.getRating(), persisted.getRating());
        assertEquals(stored.getAddress(), persisted.getAddress());
        assertEquals(stored.getPhone(), persisted.getPhone());
        assertEquals(stored.getFuelTypesOffered(), persisted.getFuelTypesOffered());
        assertEquals(stored.getDescription(), persisted.getDescription());
    }

    private void assertSubmittedFieldsEqual(JsonNode json) {
        submitted.forEach((field, value) -> {
            switch (field) {
                case "rating" -> assertEquals(Double.parseDouble(value), json.get(field).asDouble(), field);
                case "fuelTypesOffered" -> assertEquals(splitFuelTypes(value), fuelTypesOf(json), field);
                default -> assertEquals(value, json.get(field).asText(), field);
            }
        });
    }

    private void assertSubmittedFieldsEqualTo(ProviderCompany persisted) {
        submitted.forEach((field, value) -> {
            switch (field) {
                case "name" -> assertEquals(value, persisted.getName(), field);
                case "ruc" -> assertEquals(value, persisted.getRuc(), field);
                case "rating" -> assertEquals(Double.parseDouble(value), persisted.getRating(), field);
                case "address" -> assertEquals(value, persisted.getAddress(), field);
                case "phone" -> assertEquals(value, persisted.getPhone(), field);
                case "description" -> assertEquals(value, persisted.getDescription(), field);
                case "fuelTypesOffered" -> assertEquals(splitFuelTypes(value), persisted.getFuelTypesOffered(), field);
                default -> throw new IllegalArgumentException("Unknown provider field " + field);
            }
        });
    }

    private JsonNode responseJson() throws Exception {
        return objectMapper.readTree(response.getResponse().getContentAsString());
    }

    private static List<String> fuelTypesOf(JsonNode json) {
        return StreamSupport.stream(json.get("fuelTypesOffered").spliterator(), false).map(JsonNode::asText).toList();
    }

    private static List<String> splitFuelTypes(String csv) {
        return Arrays.stream(csv.split(",")).map(String::trim).toList();
    }

    /** Builds the request body with only the submitted columns, as a real client omitting fields would. */
    private String bodyOf(Map<String, String> fields) throws Exception {
        var body = new LinkedHashMap<String, Object>();
        fields.forEach((field, value) -> body.put(field, switch (field) {
            case "rating" -> Double.valueOf(value);
            case "fuelTypesOffered" -> splitFuelTypes(value);
            default -> value;
        }));
        return objectMapper.writeValueAsString(body);
    }

    private String bearer() {
        if (operator == null) {
            var buyerRole = roleRepository.findByName(Roles.ROLE_BUYER).orElseThrow();
            operator = userRepository.save(new User("gestion.proveedoras." + NEXT_SUFFIX.getAndIncrement(),
                    "encoded-password", List.of(buyerRole), null, null));
        }
        return "Bearer " + tokenService.generateToken(operator.getUsername());
    }
}
