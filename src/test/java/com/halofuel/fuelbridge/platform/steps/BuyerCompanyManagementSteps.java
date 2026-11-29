package com.halofuel.fuelbridge.platform.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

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
 * Steps for buyer-company-management.feature (TS-08): POST /api/v1/buyer-companies (public),
 * GET /api/v1/buyer-companies/{id} and PUT /api/v1/buyer-companies/{id}. Reads and updates carry a real
 * signed JWT of a persisted user, so the Bearer filter is exercised. RUCs start at 20880100001 and are
 * written in the feature, outside the ranges of the other features sharing the H2 database. Company ids
 * are always taken from the response or the repository, never assumed.
 */
public class BuyerCompanyManagementSteps {

    private static final Map<String, Function<BuyerCompany, String>> FIELDS = Map.of(
            "name", BuyerCompany::getName,
            "ruc", BuyerCompany::getRuc,
            "sector", BuyerCompany::getSector,
            "address", BuyerCompany::getAddress,
            "contactEmail", BuyerCompany::getContactEmail,
            "phone", BuyerCompany::getPhone);

    // static: Cucumber creates a new glue instance per scenario and username is unique in users.
    private static final AtomicLong NEXT_SUFFIX = new AtomicLong(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BuyerCompanyRepository buyerCompanyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BearerTokenService tokenService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Map<String, String> submitted;
    private BuyerCompany stored;
    private BuyerCompany other;
    private User operator;
    private MvcResult response;

    @Given("a stored buyer company named {string} with ruc {string}")
    public void aStoredBuyerCompany(String name, String ruc) {
        stored = buyerCompanyRepository.save(new BuyerCompany(new CreateBuyerCompanyCommand(
                name, ruc, "LOGISTICS", "Av. Argentina 2100, Lima", "compras@empresa.example", "+51912345678")));
        assertNotNull(stored.getId());
    }

    @Given("another stored buyer company named {string} with ruc {string}")
    public void anotherStoredBuyerCompany(String name, String ruc) {
        other = buyerCompanyRepository.save(new BuyerCompany(new CreateBuyerCompanyCommand(name, ruc, "LOGISTICS", "Av. Argentina 2100, Lima", "compras@empresa.example", "+51912345678")));
        assertNotNull(other.getId());
    }

    @When("a client registers a buyer company with:")
    public void aClientRegistersABuyerCompany(DataTable table) throws Exception {
        submitted = table.asMaps().get(0);
        // The registration endpoint is public: no credentials are sent.
        response = mockMvc.perform(post("/api/v1/buyer-companies")
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @When("the operator requests the stored buyer company by id")
    public void theOperatorRequestsTheStoredBuyerCompanyById() throws Exception {
        response = mockMvc.perform(get("/api/v1/buyer-companies/{companyId}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())).andReturn();
    }

    @When("the operator updates the stored buyer company with:")
    public void theOperatorUpdatesTheStoredBuyerCompany(DataTable table) throws Exception {
        submitted = table.asMaps().get(0);
        response = mockMvc.perform(put("/api/v1/buyer-companies/{companyId}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @Then("the buyer company CRUD response status code should be {int}")
    public void theStatusCodeShouldBe(int expectedStatus) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("the buyer company CRUD response should show the submitted data with a generated id")
    public void theResponseShouldShowTheSubmittedDataWithAGeneratedId() throws Exception {
        var json = responseJson();
        assertTrue(json.get("id").asLong() > 0, json.toString());
        assertSubmittedFieldsEqual(json);
    }

    @Then("the buyer company CRUD response should show the submitted data with the stored id")
    public void theResponseShouldShowTheSubmittedDataWithTheStoredId() throws Exception {
        var json = responseJson();
        assertEquals(stored.getId(), json.get("id").asLong());
        assertSubmittedFieldsEqual(json);
    }

    @Then("the buyer company CRUD response should show the stored buyer company")
    public void theResponseShouldShowTheStoredBuyerCompany() throws Exception {
        var json = responseJson();
        assertEquals(stored.getId(), json.get("id").asLong());
        FIELDS.forEach((field, getter) -> assertEquals(getter.apply(stored), json.get(field).asText(), field));
    }

    @Then("the registered buyer company should be stored with the submitted data")
    public void theRegisteredBuyerCompanyShouldBeStored() throws Exception {
        var id = responseJson().get("id").asLong();
        var persisted = buyerCompanyRepository.findById(id).orElseThrow();
        submitted.forEach((field, value) -> assertEquals(value, FIELDS.get(field).apply(persisted), field));
    }

    @Then("the stored buyer company should hold the submitted data")
    public void theStoredBuyerCompanyShouldHoldTheSubmittedData() {
        var persisted = buyerCompanyRepository.findById(stored.getId()).orElseThrow();
        submitted.forEach((field, value) -> assertEquals(value, FIELDS.get(field).apply(persisted), field));
    }

    @Then("the buyer company fields {string} should be empty in the response and in storage")
    public void theFieldsShouldBeEmpty(String fieldList) throws Exception {
        var json = responseJson();
        var persisted = buyerCompanyRepository.findById(stored.getId()).orElseThrow();
        for (var field : fieldList.split(",")) {
            var name = field.trim();
            assertTrue(json.get(name).isNull(), name + " should be null in the response: " + json);
            assertNull(FIELDS.get(name).apply(persisted), name + " should be null in storage");
        }
    }

    @Then("the buyer company CRUD error should be a conflict mentioning ruc {string}")
    public void theErrorShouldBeAConflictMentioningRuc(String ruc) throws Exception {
        var json = responseJson();
        assertEquals("BUYERCOMPANY_CONFLICT", json.get("code").asText(), json.toString());
        assertTrue(json.get("details").asText().contains(ruc), json.toString());
    }

    @Then("the buyer company CRUD error should not expose database details")
    public void theErrorShouldNotExposeDatabaseDetails() throws Exception {
        var body = response.getResponse().getContentAsString().toLowerCase();
        for (var leak : List.of("sql", "constraint", "insert into", "index", "buyer_companies", "jdbc", "hibernate")) {
            assertFalse(body.contains(leak), "the error body leaks \"" + leak + "\": " + body);
        }
    }

    @Then("only one buyer company should be stored with ruc {string}")
    public void onlyOneCompanyShouldBeStoredWithRuc(String ruc) {
        assertEquals(1, buyerCompanyRepository.findAll().stream().filter(company -> ruc.equals(company.getRuc())).count());
    }

    @Then("the stored buyer company should keep its name {string} and ruc {string}")
    public void theStoredCompanyShouldKeepItsData(String name, String ruc) {
        var persisted = buyerCompanyRepository.findById(stored.getId()).orElseThrow();
        assertEquals(name, persisted.getName());
        assertEquals(ruc, persisted.getRuc());
    }

    // The RUC travels as a quoted step parameter because Cucumber trims the spaces of table cells.
    @When("a client registers a buyer company named {string} with ruc {string}")
    public void aClientRegistersACompanyWithRuc(String name, String ruc) throws Exception {
        submitted = new LinkedHashMap<>();
        submitted.put("name", name);
        submitted.put("ruc", ruc);
        response = mockMvc.perform(post("/api/v1/buyer-companies")
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @When("the operator updates the stored buyer company changing its ruc to {string}")
    public void theOperatorChangesTheRucOfTheStoredCompany(String ruc) throws Exception {
        submitted = new LinkedHashMap<>();
        submitted.put("name", stored.getName());
        submitted.put("ruc", ruc);
        response = mockMvc.perform(put("/api/v1/buyer-companies/{id}", stored.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(APPLICATION_JSON).content(bodyOf(submitted))).andReturn();
    }

    @Then("the buyer company CRUD response should show ruc {string}")
    public void theResponseShouldShowRuc(String ruc) throws Exception {
        assertEquals(ruc, responseJson().get("ruc").asText());
    }

    @Then("the registered buyer company should be stored with ruc {string}")
    public void theRegisteredCompanyShouldBeStoredWithRuc(String ruc) throws Exception {
        var persisted = buyerCompanyRepository.findById(responseJson().get("id").asLong()).orElseThrow();
        assertEquals(ruc, persisted.getRuc());
    }

    @Then("no buyer company should be stored with a ruc containing surrounding spaces")
    public void noCompanyShouldHaveASpacePaddedRuc() {
        var padded = buyerCompanyRepository.findAll().stream()
                .map(company -> company.getRuc()).filter(ruc -> ruc != null && !ruc.equals(ruc.strip())).toList();
        assertTrue(padded.isEmpty(), "space-padded RUCs stored: " + padded);
    }

    @Then("the stored buyer company should keep all its original data")
    public void theStoredCompanyShouldKeepAllItsOriginalData() {
        var persisted = buyerCompanyRepository.findById(stored.getId()).orElseThrow();
        assertEquals(stored.getName(), persisted.getName());
        assertEquals(stored.getRuc(), persisted.getRuc());
        assertEquals(stored.getSector(), persisted.getSector());
        assertEquals(stored.getAddress(), persisted.getAddress());
        assertEquals(stored.getContactEmail(), persisted.getContactEmail());
        assertEquals(stored.getPhone(), persisted.getPhone());
    }

    private void assertSubmittedFieldsEqual(JsonNode json) {
        submitted.forEach((field, value) -> assertEquals(value, json.get(field).asText(), field));
    }

    private JsonNode responseJson() throws Exception {
        return objectMapper.readTree(response.getResponse().getContentAsString());
    }

    private String bodyOf(Map<String, String> fields) throws Exception {
        return objectMapper.writeValueAsString(new LinkedHashMap<>(fields));
    }

    private String bearer() {
        if (operator == null) {
            var buyerRole = roleRepository.findByName(Roles.ROLE_BUYER).orElseThrow();
            operator = userRepository.save(new User("gestion.compradoras." + NEXT_SUFFIX.getAndIncrement(),
                    "encoded-password", List.of(buyerRole), null, null));
        }
        return "Bearer " + tokenService.generateToken(operator.getUsername());
    }
}
