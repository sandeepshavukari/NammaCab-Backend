package com.cts.payment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        // Stripe
        "stripe.secretKey=test_secret_key",
        "stripe.publishableKey=test_publishable_key",

        // Frontend
        "FRONTEND_URL=http://localhost:3000",

        // Use H2 in-memory DB instead of MySQL
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driverClassName=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",

        // Disable Eureka registration (no Eureka server in test)
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false",

        // Disable Spring Cloud config server lookup (if any)
        "spring.cloud.config.enabled=false",
        "spring.cloud.discovery.enabled=false"
})
class CabBookingSystemApplicationTests {

    @Test
    void contextLoads() {
    }

}
