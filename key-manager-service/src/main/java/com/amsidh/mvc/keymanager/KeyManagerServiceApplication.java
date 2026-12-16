package com.amsidh.mvc.keymanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OAuth 2.0 Key Manager, Access/Refresh Token Issuer, and JWKS Authorization Service.
 */
@SpringBootApplication
public class KeyManagerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(KeyManagerServiceApplication.class, args);
    }
}
