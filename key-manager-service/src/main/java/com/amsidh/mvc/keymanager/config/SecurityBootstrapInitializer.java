package com.amsidh.mvc.keymanager.config;

import com.amsidh.mvc.keymanager.entity.AuthUser;
import com.amsidh.mvc.keymanager.entity.OAuthClient;
import com.amsidh.mvc.keymanager.repository.AuthUserRepository;
import com.amsidh.mvc.keymanager.repository.OAuthClientRepository;
import com.amsidh.mvc.keymanager.service.RsaKeyManagerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotently seeds banking identities (Teller, KYC Officer, Admin, Customers)
 * and OAuth 2.0 clients plus an initial RSA-2048 signing key on startup.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SecurityBootstrapInitializer implements ApplicationRunner {

    private final AuthUserRepository userRepository;
    private final OAuthClientRepository clientRepository;
    private final RsaKeyManagerService rsaKeyManagerService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        rsaKeyManagerService.getOrCreateActiveSigningKey();

        seedUser("teller1", "BankTeller@123", "Senior Bank Teller", "teller1@banking.com", null,
                "ROLE_BANK_TELLER,ROLE_KYC_OFFICER,ROLE_LOAN_OFFICER,ROLE_CARD_OFFICER");
        seedUser("kyc1", "KycOfficer@123", "KYC Compliance Officer", "kyc1@banking.com", null,
                "ROLE_KYC_OFFICER");
        seedUser("admin1", "BankAdmin@123", "Banking Operations Admin", "admin@banking.com", null,
                "ROLE_ADMIN,ROLE_BANK_TELLER,ROLE_KYC_OFFICER,ROLE_LOAN_OFFICER,ROLE_CARD_OFFICER");
        seedUser("meera.customer", "Customer@123", "Meera Tech Solutions", "meera@example.com", "CUST-021E9D3B",
                "ROLE_CUSTOMER");
        seedUser("rohit.customer", "Customer@123", "Rohit Kulkarni", "rohit@example.com", "CUST-ROHIT-002",
                "ROLE_CUSTOMER");

        seedClient("banking-portal-client", "banking-portal-secret",
                "password,refresh_token", "openid banking.read banking.write",
                "ROLE_PORTAL", 900, 604800);
        seedClient("loan-service-client", "loan-service-secret",
                "client_credentials", "internal.read",
                "ROLE_SERVICE", 900, 0);
        seedClient("card-service-client", "card-service-secret",
                "client_credentials", "internal.read",
                "ROLE_SERVICE", 900, 0);
        seedClient("k6-e2e-client", "k6-e2e-secret",
                "client_credentials,password,refresh_token", "openid banking.read banking.write internal.read",
                "ROLE_ADMIN,ROLE_BANK_TELLER,ROLE_KYC_OFFICER,ROLE_LOAN_OFFICER,ROLE_CARD_OFFICER,ROLE_SERVICE", 3600, 604800);
    }

    private void seedUser(String username, String rawPassword, String fullName, String email, String customerId, String roles) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        try {
            userRepository.save(AuthUser.builder()
                    .username(username)
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .fullName(fullName)
                    .email(email)
                    .customerId(customerId)
                    .roles(roles)
                    .enabled(true)
                    .build());
            log.info("Seeded auth user username={} roles={}", username, roles);
        } catch (DataIntegrityViolationException ignored) {
            // Seeded concurrently by sibling pod
        }
    }

    private void seedClient(String clientId, String rawSecret, String grants, String scopes, String roles, long accessTtl, long refreshTtl) {
        if (clientRepository.existsByClientId(clientId)) {
            return;
        }
        try {
            clientRepository.save(OAuthClient.builder()
                    .clientId(clientId)
                    .clientSecretHash(passwordEncoder.encode(rawSecret))
                    .grantTypes(grants)
                    .scopes(scopes)
                    .roles(roles)
                    .accessTokenTtlSeconds(accessTtl)
                    .refreshTokenTtlSeconds(refreshTtl)
                    .enabled(true)
                    .build());
            log.info("Seeded OAuth client clientId={} grants={}", clientId, grants);
        } catch (DataIntegrityViolationException ignored) {
            // Seeded concurrently by sibling pod
        }
    }
}
