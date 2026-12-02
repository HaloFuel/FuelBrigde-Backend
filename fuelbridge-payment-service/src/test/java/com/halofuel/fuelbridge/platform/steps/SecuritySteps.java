package com.halofuel.fuelbridge.platform.steps;

import com.halofuel.fuelbridge.platform.payment.infrastructure.security.tokens.jwt.BearerTokenService;

import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Verifies that the payment service only accepts requests carrying a valid JWT signed
 * with the secret shared with Identity &amp; Access (T10.06). Completes the @Security
 * scenarios that the other services added in T09.12. The scenarios run through MockMvc,
 * which applies the same Spring Security filter chain as the deployed service.
 */
public class SecuritySteps {

    private static final String PROTECTED_ENDPOINT = "/api/v1/payments";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BearerTokenService tokens;

    private int lastStatus;

    @When("the payments are requested without a token")
    public void requestedWithoutToken() throws Exception {
        send(null);
    }

    @When("the payments are requested with a tampered token")
    public void requestedWithTamperedToken() throws Exception {
        send(tamper(tokens.generateToken("buyer")));
    }

    @When("the payments are requested with the token {string}")
    public void requestedWithToken(String token) throws Exception {
        send(token);
    }

    @When("the payments are requested with a valid token")
    public void requestedWithValidToken() throws Exception {
        send(tokens.generateToken("buyer"));
    }

    @Then("the payment request is rejected with status {int}")
    public void thePaymentRequestIsRejectedWithStatus(int expectedStatus) {
        assertEquals(expectedStatus, lastStatus);
    }

    @Then("the payment request is accepted with status {int}")
    public void thePaymentRequestIsAcceptedWithStatus(int expectedStatus) {
        assertEquals(expectedStatus, lastStatus);
    }

    private void send(String token) throws Exception {
        var request = get(PROTECTED_ENDPOINT);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        lastStatus = mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    /**
     * Changes the first character of the signature so the token no longer verifies.
     * The last character is avoided because its low bits can be Base64 padding.
     */
    private static String tamper(String jwt) {
        int signatureStart = jwt.lastIndexOf('.') + 1;
        char first = jwt.charAt(signatureStart);
        return jwt.substring(0, signatureStart) + (first == 'A' ? 'B' : 'A') + jwt.substring(signatureStart + 1);
    }
}
