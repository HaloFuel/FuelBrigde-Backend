package com.halofuel.fuelbridge.platform.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Steps for user-queries.feature (TS-07): GET /api/v1/users and GET /api/v1/users/{userId}. The caller
 * carries a real signed JWT of a persisted ROLE_BUYER user, so the Bearer filter and the authorization
 * rules are exercised end to end. Company and provider ids start at 880301 so they never collide with
 * the ids of the other features that share the same H2 database.
 */
public class UserQueriesSteps {

    // static: Cucumber creates a new glue instance per scenario and username is unique in users.
    private static final AtomicLong NEXT_SUFFIX = new AtomicLong(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BearerTokenService tokenService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Map<String, User> queryableUsers = new HashMap<>();
    private User caller;
    private MvcResult response;

    @Given("a signed-in buyer named {string}")
    public void aSignedInBuyerNamed(String username) {
        caller = saveBuyer(username, null, null);
    }

    @Given("a queryable user named {string} linked to company {long}")
    public void aQueryableUserLinkedToCompany(String username, Long companyId) {
        queryableUsers.put(username, saveBuyer(username, companyId, null));
    }

    @Given("a queryable user named {string} linked to provider {long}")
    public void aQueryableUserLinkedToProvider(String username, Long providerId) {
        queryableUsers.put(username, saveBuyer(username, null, providerId));
    }

    @When("the signed-in buyer requests the list of users")
    public void theSignedInBuyerRequestsTheListOfUsers() throws Exception {
        response = mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, bearer())).andReturn();
    }

    @When("the signed-in buyer requests the queryable user {string} by id")
    public void theSignedInBuyerRequestsTheQueryableUserById(String username) throws Exception {
        var target = queryableUsers.get(username);
        response = mockMvc.perform(
                get("/api/v1/users/{userId}", target.getId()).header(HttpHeaders.AUTHORIZATION, bearer())
        ).andReturn();
    }

    @When("the signed-in buyer requests the user with id {long}")
    public void theSignedInBuyerRequestsTheUserWithId(Long userId) throws Exception {
        response = mockMvc.perform(
                get("/api/v1/users/{userId}", userId).header(HttpHeaders.AUTHORIZATION, bearer())
        ).andReturn();
    }

    @Then("the user query error should be {string} with a message naming user {long}")
    public void theUserQueryErrorShouldBe(String code, Long userId) throws Exception {
        JsonNode body = objectMapper.readTree(response.getResponse().getContentAsString());
        assertEquals(code, body.get("code").asText());
        assertTrue(body.get("message").asText().contains("User not found"), body.toString());
        assertTrue(body.get("message").asText().contains(String.valueOf(userId)), body.toString());
    }

    @Then("the user query response status code should be {int}")
    public void theUserQueryResponseStatusCodeShouldBe(int expectedStatus) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("the user list should include the queryable user {string} linked to company {long}")
    public void theUserListShouldIncludeLinkedToCompany(String username, Long companyId) throws Exception {
        var item = findInList(queryableUsers.get(username));
        assertEquals(companyId, item.get("companyId").asLong());
        assertTrue(item.get("providerId").isNull());
    }

    @Then("the user list should include the queryable user {string} linked to provider {long}")
    public void theUserListShouldIncludeLinkedToProvider(String username, Long providerId) throws Exception {
        var item = findInList(queryableUsers.get(username));
        assertEquals(providerId, item.get("providerId").asLong());
        assertTrue(item.get("companyId").isNull());
    }

    @Then("the user detail should show the queryable user {string} linked to company {long}")
    public void theUserDetailShouldShow(String username, Long companyId) throws Exception {
        var target = queryableUsers.get(username);
        JsonNode body = objectMapper.readTree(response.getResponse().getContentAsString());
        assertEquals(target.getId(), body.get("id").asLong());
        assertEquals(target.getUsername(), body.get("username").asText());
        assertEquals(companyId, body.get("companyId").asLong());
        assertTrue(body.get("providerId").isNull());
        assertEquals("ROLE_BUYER", body.get("roles").get(0).asText());
    }

    @Then("the user query response should not expose any password")
    public void theUserQueryResponseShouldNotExposeAnyPassword() throws Exception {
        assertFalse(response.getResponse().getContentAsString().toLowerCase().contains("password"));
    }

    private JsonNode findInList(User target) throws Exception {
        JsonNode body = objectMapper.readTree(response.getResponse().getContentAsString());
        assertTrue(body.isArray(), "the users endpoint must answer an array");
        for (JsonNode item : body) {
            if (item.get("id").asLong() == target.getId()) {
                assertEquals(target.getUsername(), item.get("username").asText());
                return item;
            }
        }
        throw new AssertionError("user " + target.getUsername() + " is not in the list");
    }

    private User saveBuyer(String username, Long companyId, Long providerId) {
        var buyerRole = roleRepository.findByName(Roles.ROLE_BUYER).orElseThrow();
        var saved = userRepository.save(new User(username + "." + NEXT_SUFFIX.getAndIncrement(),
                "encoded-password", List.of(buyerRole), companyId, providerId));
        assertNotNull(saved.getId());
        return saved;
    }

    private String bearer() {
        return "Bearer " + tokenService.generateToken(caller.getUsername());
    }
}
