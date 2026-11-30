package com.halofuel.fuelbridge.platform.steps;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RevokedTokenRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Steps for the "unexpected failure" scenarios (TS-01 S3 login, TS-03 S3 logout). A repository, wrapped in a
 * spy that otherwise calls the real code, throws an exception no business rule expects, like a database that
 * went away. The scenarios prove the response says nothing of it and that the real error is logged.
 */
public class UnexpectedFailureSteps {

    private static final String SIGN_IN_URL = "/api/v1/authentication/sign-in";
    private static final String FORGOT_URL = "/api/v1/authentication/forgot-password";
    private static final String SIGN_OUT_URL = "/api/v1/authentication/sign-out";
    private static final AtomicLong NEXT_SUFFIX = new AtomicLong(1);

    // What the real error says. None of it may reach the client.
    private static final String MAIL_DETAIL = "SMTP connection to smtp.interno:587 refused; mailer credentials rejected";
    private static final String INTERNAL_DETAIL = "JDBC connection to jdbc:mysql://db.interno:3306/fuelbridge_platform "
            + "refused; Hibernate could not open Session; SQL [select u1_0.id from users u1_0 where u1_0.username=?]";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    @Qualifier("hashingServiceImpl")
    private HashingService hashingService;

    @Autowired
    private BearerTokenService tokenService;

    @Autowired
    private RecordingPasswordResetNotifier notifier;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private RuntimeException injected;
    private String internalDetail;
    private User resetUser;
    private ListAppender<ILoggingEvent> logCapture;
    private String bearerToken;
    private MvcResult response;

    @Given("the user store will fail unexpectedly when looking up {string}")
    public void theUserStoreWillFailWhenLookingUp(String username) {
        injected = newFailure();
        internalDetail = INTERNAL_DETAIL;
        captureLogs();
        Mockito.doThrow(injected).when(userRepository).findByUsername(username);
    }

    @Given("a signed-in user whose revocation cannot be stored")
    public void aSignedInUserWhoseRevocationCannotBeStored() {
        var user = userRepository.save(new User("logout.falla." + NEXT_SUFFIX.getAndIncrement(),
                hashingService.encode("Logout!Clave2026")));
        bearerToken = tokenService.generateToken(user.getUsername());
        injected = newFailure();
        internalDetail = INTERNAL_DETAIL;
        captureLogs();
        // Only the save fails: the Bearer filter reads the revocation list and must still let the request in.
        Mockito.doThrow(injected).when(revokedTokenRepository).save(ArgumentMatchers.any());
    }

    @Given("a user whose password reset message cannot be delivered")
    public void aUserWhosePasswordResetMessageCannotBeDelivered() {
        resetUser = userRepository.save(new User("reset.falla." + NEXT_SUFFIX.getAndIncrement() + "@empresa.example",
                hashingService.encode("Reset!Clave2026")));
        internalDetail = MAIL_DETAIL;
        injected = new IllegalStateException(MAIL_DETAIL);
        captureLogs();
        notifier.failWith(injected);
    }

    @When("the user attempts to request a password reset")
    public void theUserAttemptsToRequestAPasswordReset() throws Exception {
        response = mockMvc.perform(post(FORGOT_URL).contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", resetUser.getUsername())))).andReturn();
    }

    @Then("no reset token should remain stored for that user")
    public void noResetTokenShouldRemainStored() {
        var rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM password_reset_tokens WHERE user_id = ?", Integer.class, resetUser.getId());
        assertEquals(0, rows, "a token nobody received must not be left usable");
    }

    @When("the developer attempts to sign in as {string} with password {string}")
    public void theDeveloperAttemptsToSignIn(String username, String password) throws Exception {
        response = mockMvc.perform(post(SIGN_IN_URL).contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andReturn();
    }

    @When("the user attempts to sign out")
    public void theUserAttemptsToSignOut() throws Exception {
        response = mockMvc.perform(post(SIGN_OUT_URL).header("Authorization", "Bearer " + bearerToken)).andReturn();
    }

    @Then("the unexpected-failure response status code should be {int}")
    public void theStatusShouldBe(int expectedStatus) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getResponse().getStatus());
    }

    @Then("the unexpected-failure response should be generic and hide the real error")
    public void theResponseShouldHideTheRealError() throws Exception {
        var raw = response.getResponse().getContentAsString();
        var body = objectMapper.readTree(raw);
        assertEquals("UNEXPECTED_ERROR", body.get("code").asText(), raw);
        assertEquals("An unexpected error occurred", body.get("details").asText(), raw);
        var lower = raw.toLowerCase(Locale.ROOT);
        for (var forbidden : List.of(
                internalDetail, "db.interno", "smtp.interno", "refused", "smtp",
                injected.getClass().getName(), injected.getClass().getSimpleName(),
                "sql", "jdbc", "hibernate", "mysql", "select ")) {
            assertFalse(lower.contains(forbidden.toLowerCase(Locale.ROOT)),
                    "the response must not contain '" + forbidden + "': " + raw);
        }
    }

    @Then("the real error should have been logged")
    public void theRealErrorShouldHaveBeenLogged() {
        // Any ERROR event that carries the very exception thrown, whichever logger or message wrote it.
        var logged = logCapture.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
                .map(ILoggingEvent::getThrowableProxy)
                .anyMatch(proxy -> proxy instanceof ThrowableProxy tp && tp.getThrowable() == injected);
        assertTrue(logged, "no ERROR log event carried the injected exception");
    }

    @After
    public void restoreRepositories() {
        Mockito.reset(userRepository, revokedTokenRepository);
        notifier.reset();
        if (logCapture != null) {
            ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).detachAppender(logCapture);
            logCapture.stop();
            logCapture = null;
        }
    }

    private void captureLogs() {
        logCapture = new ListAppender<>();
        logCapture.start();
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).addAppender(logCapture);
    }

    private static DataAccessResourceFailureException newFailure() {
        return new DataAccessResourceFailureException(INTERNAL_DETAIL);
    }
}
