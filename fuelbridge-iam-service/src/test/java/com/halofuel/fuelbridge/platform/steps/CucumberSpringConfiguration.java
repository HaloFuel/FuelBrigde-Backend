package com.halofuel.fuelbridge.platform.steps;

import com.halofuel.fuelbridge.platform.FuelBridgeIamServiceApplication;

import io.cucumber.spring.CucumberContextConfiguration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring context shared by every Cucumber scenario of the IAM service. Unlike the monolith's, it has no
 * stubs for other services: IAM calls none of them yet.
 */
@CucumberContextConfiguration
@SpringBootTest(classes = FuelBridgeIamServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class CucumberSpringConfiguration {
}
