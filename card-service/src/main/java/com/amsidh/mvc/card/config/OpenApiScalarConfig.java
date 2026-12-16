package com.amsidh.mvc.card.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures OpenAPI 3 metadata exposed at /v3/api-docs and rendered by Scalar at /scalar.
 */
@Configuration
public class OpenApiScalarConfig {

    @Bean
    public OpenAPI serviceOpenApi(@Value("${spring.application.name:card-service}") String serviceName) {
        return new OpenAPI()
                .info(new Info()
                        .title(serviceName + " API")
                        .version("v1")
                        .description("Interactive OpenAPI + Scalar API Reference for " + serviceName
                                + " (Debit & Credit Card Issuance, Lifecycle, Limits, and Authorization)")
                        .contact(new Contact().name("Platform Architecture Team")));
    }
}
