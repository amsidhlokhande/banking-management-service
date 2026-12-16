package com.amsidh.mvc.keymanager.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiScalarConfig {

    @Bean
    public OpenAPI keyManagerOpenApi(@Value("${spring.application.name}") String serviceName) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .info(new Info()
                        .title(serviceName + " API")
                        .version("v1")
                        .description("OAuth 2.0 Authorization, Token Lifecycle (Access & Rotating Refresh Tokens), and RSA JWKS Service")
                        .contact(new Contact().name("Banking Platform Security Team")));
    }
}
