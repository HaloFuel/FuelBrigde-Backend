package com.halofuel.fuelbridge.platform.steps;

import com.halofuel.fuelbridge.platform.FuelBridgeIamServiceApplication;

import io.cucumber.spring.CucumberContextConfiguration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RevokedTokenRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Spring context shared by every Cucumber scenario of the IAM service. The order source is an HTTP stub, so the
 * company details read their history over real HTTP exactly as in production.
 */
@CucumberContextConfiguration
@SpringBootTest(classes = FuelBridgeIamServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CucumberSpringConfiguration.StubConfiguration.class)
public class CucumberSpringConfiguration {

    private static final OrderingHttpStub ORDERING_SERVICE = new OrderingHttpStub();

    // Spies that call the real repositories. They only fail where unexpected-failures steps arm them, so the
    // other scenarios are unaffected (UnexpectedFailureSteps resets them after each scenario).
    @MockitoSpyBean
    UserRepository userRepositorySpy;

    @MockitoSpyBean
    RevokedTokenRepository revokedTokenRepositorySpy;

    @DynamicPropertySource
    static void orderingServiceProperties(DynamicPropertyRegistry registry) {
        registry.add("ordering.service.url", ORDERING_SERVICE::baseUrl);
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class StubConfiguration {

        @Bean(destroyMethod = "close")
        public OrderingHttpStub orderingHttpStub() {
            return ORDERING_SERVICE;
        }

        // Replaces the log-only production adapter, so scenarios see exactly what is handed to the notifier.
        @Bean
        @Primary
        public RecordingPasswordResetNotifier recordingPasswordResetNotifier() {
            return new RecordingPasswordResetNotifier();
        }
    }
}
