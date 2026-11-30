package com.halofuel.fuelbridge.platform;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "PLATFORM_SERVICE_URL=http://localhost:9999",
    "ORDERING_SERVICE_URL=http://localhost:9999",
    "INVENTORY_SERVICE_URL=http://localhost:9999",
    "CATALOG_SERVICE_URL=http://localhost:9999",
    "NOTIFICATION_SERVICE_URL=http://localhost:9999",
    "REPORTING_SERVICE_URL=http://localhost:9999",
    "EQUIPMENT_SERVICE_URL=http://localhost:9999",
    "PAYMENT_SERVICE_URL=http://localhost:9999",
    "FULFILLMENT_SERVICE_URL=http://localhost:9999",
    "IAM_SERVICE_URL=http://localhost:9999"
})
class FuelBridgeApiGatewayApplicationTests {

    @Test
    void contextLoads() {
    }
}
