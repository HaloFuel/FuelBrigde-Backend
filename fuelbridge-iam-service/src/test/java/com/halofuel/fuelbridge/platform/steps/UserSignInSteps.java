package com.halofuel.fuelbridge.platform.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Steps for user-sign-in.feature (TS-01): POST /api/v1/authentication/sign-in. The request goes through the
 * real security chain without any authentication, as the endpoint is public. The account is stored with a
 * hashed password, exactly as sign-up leaves it, so the real credential check runs.
 */
public class UserSignInSteps {

    private static final String SIGN_IN_URL = "/api/v1/authentication/sign-in";
    private static final String PROTECTED_URL = "/api/v1/users";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    @Qualifier("hashingServiceImpl")
    private HashingService hashingService;

    @Autowired
    private BearerTokenService tokenService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MvcResult response;
    private MvcResult previousResponse;

    @Given("an account for {string} with password {string}")
    public void anAccountForWithPassword(String username, String password) {
        userRepository.save(new User(username, hashingService.encode(password)));
    }

    @When("the developer signs in as {string} with password {string}")
    public void theDeveloperSignsIn(String username, String password) throws Exception {
        previousResponse = response;
        response = mockMvc.perform(post(SIGN_IN_URL)
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andReturn();
    }

    @Then("the sign-in response status code should be {int}")
    public void theSignInResponseStatusCodeShouldBe(int expectedStatus) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("both sign-in responses should have status {int}")
    public void bothSignInResponsesShouldHaveStatus(int expectedStatus) {
        assertNotNull(previousResponse, "two sign-in attempts are needed");
        assertEquals(expectedStatus, previousResponse.getResponse().getStatus());
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("both sign-in responses should be identical in content type and body")
    public void bothSignInResponsesShouldBeIdentical() throws Exception {
        assertNotNull(previousResponse, "two sign-in attempts are needed");
        assertEquals(previousResponse.getResponse().getContentType(), response.getResponse().getContentType());
        assertEquals(previousResponse.getResponse().getContentAsString(), response.getResponse().getContentAsString());
        assertFalse(response.getResponse().getContentAsString().isBlank());
    }

    @Then("the sign-in error should be the generic {string} that names neither account")
    public void theSignInErrorShouldBeGeneric(String code) throws Exception {
        var raw = response.getResponse().getContentAsString();
        assertEquals(code, body().get("code").asText(), raw);
        assertFalse(raw.contains("login.invalido.ts01") || raw.contains("nadie.registrado.ts01"), raw);
        assertFalse(raw.toUpperCase().contains("NOT_FOUND"), raw);
    }

    @Then("the sign-in response should identify the account {string} and not expose any password")
    public void theSignInResponseShouldIdentifyTheAccount(String username) throws Exception {
        var body = body();
        assertEquals(username, body.get("username").asText());
        var stored = userRepository.findByUsername(username).orElseThrow();
        assertEquals(stored.getId(), body.get("id").asLong());
        assertFalse(body.has("password"), body.toString());
    }

    @Then("the sign-in token should be a valid JWT issued for {string} that has not expired")
    public void theSignInTokenShouldBeAValidJwt(String username) throws Exception {
        var token = body().get("token").asText();
        assertFalse(token.isBlank());
        assertEquals(3, token.split("\\.").length, "a JWT has header, payload and signature");
        assertTrue(tokenService.validateToken(token), "the signature and the expiry must verify");
        assertEquals(username, tokenService.getUsernameFromToken(token));
        assertTrue(tokenService.getExpirationFromToken(token).isAfter(Instant.now()));
    }

    @Then("the sign-in token should be accepted by a protected endpoint")
    public void theSignInTokenShouldBeAcceptedByAProtectedEndpoint() throws Exception {
        var token = body().get("token").asText();
        var protectedResponse = mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, protectedResponse.getResponse().getStatus());
    }

    private JsonNode body() throws Exception {
        assertNotNull(response);
        return objectMapper.readTree(response.getResponse().getContentAsString());
    }
}
