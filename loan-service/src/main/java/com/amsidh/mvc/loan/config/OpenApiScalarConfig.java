package com.amsidh.mvc.loan.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures OpenAPI 3 specification metadata served by SpringDoc and Scalar UI (/scalar).
 */
@Configuration
public class OpenApiScalarConfig {

    @Bean
    public OpenAPI serviceOpenApi(@Value("${spring.application.name:loan-service}") String serviceName) {
        return new OpenAPI()
                .info(new Info()
                        .title(serviceName + " API")
                        .version("v1")
                        .description("Loan Origination & Servicing API (Personal, Home, Car Loans) with Scalar UI")
                        .contact(new Contact().name("Platform Architecture Team")));
    }
}
