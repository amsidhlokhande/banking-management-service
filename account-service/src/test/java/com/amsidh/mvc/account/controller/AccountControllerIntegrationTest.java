package com.amsidh.mvc.account.controller;

import com.amsidh.mvc.account.messaging.AccountEventProducer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccountEventProducer accountEventProducer;

    @Test
    void fullAccountLifecycleShouldSucceedAndEnforceStandardErrors() throws Exception {
        String createPayload = """
                {
                  "accountType": "SAVINGS",
                  "fullName": "Priya Nair",
                  "email": "priya.nair@example.com",
                  "phone": "+919876543210",
                  "dateOfBirth": "1994-08-15",
                  "panNumber": "FGHIJ5678K",
                  "aadhaarNumber": "987654321098",
                  "address": "HSR Layout, Bengaluru",
                  "initialDeposit": 5000.00
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/accounts")
                        .header("X-Correlation-Id", "corr-e2e-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.accountType").value("SAVINGS"))
                .andExpect(jsonPath("$.data.maskedPan").value("FG*****78K"))
                .andExpect(jsonPath("$.data.maskedEmail").value("pr***@example.com"))
                .andReturn();

        JsonNode createdRoot = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String accountNumber = createdRoot.path("data").path("accountNumber").asText();
        assertThat(accountNumber).startsWith("ACC");

        // Update KYC -> VERIFIED
        String kycPayload = """
                {
                  "email": "priya.nair@example.com",
                  "phone": "+919876543210",
                  "address": "Koramangala, Bengaluru",
                  "kycStatus": "VERIFIED"
                }
                """;
        mockMvc.perform(put("/api/v1/accounts/{accountNumber}/kyc", accountNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(kycPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kycStatus").value("VERIFIED"));

        // Credit 2000.00
        String creditPayload = """
                {
                  "txnType": "CREDIT",
                  "amount": 2000.00,
                  "description": "Bonus deposit"
                }
                """;
        mockMvc.perform(post("/api/v1/accounts/{accountNumber}/transactions", accountNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(creditPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.balanceAfter").value(7000.00));

        // Debit exceeding minBalance -> 422 ERR_INSUFFICIENT_FUNDS
        String overdrawPayload = """
                {
                  "txnType": "DEBIT",
                  "amount": 6500.00,
                  "description": "Excessive withdrawal"
                }
                """;
        mockMvc.perform(post("/api/v1/accounts/{accountNumber}/transactions", accountNumber)
                        .header("X-Correlation-Id", "corr-e2e-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overdrawPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ERR_INSUFFICIENT_FUNDS"))
                .andExpect(jsonPath("$.correlationId").value("corr-e2e-422"))
                .andExpect(jsonPath("$.service").value("account-service"));

        // GET account summary (async-enriched) + list + validation contract
        mockMvc.perform(get("/api/v1/accounts/{accountNumber}", accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentTransactions").isArray());

        mockMvc.perform(get("/api/v1/accounts?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").isNumber());

        mockMvc.perform(get("/api/v1/accounts/{accountNumber}/validation", accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleForLoan").value(true))
                .andExpect(jsonPath("$.data.eligibleForCard").value(true));

        // Mark DORMANT then reactivate (allowed because KYC is VERIFIED)
        mockMvc.perform(patch("/api/v1/accounts/{accountNumber}/dormancy", accountNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"DORMANT\",\"reason\":\"Inactivity\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DORMANT"));

        mockMvc.perform(patch("/api/v1/accounts/{accountNumber}/dormancy", accountNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"ACTIVE\",\"reason\":\"Customer verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Dormancy sweep endpoint
        mockMvc.perform(post("/api/v1/accounts/dormancy/sweep?inactiveDays=180"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inactiveDaysThreshold").value(180));
    }

    @Test
    void errorResponsesMustIncludeAllEightStandardKeys() throws Exception {
        // 404 Not Found check
        mockMvc.perform(get("/api/v1/accounts/ACC999999999999")
                        .header("X-Correlation-Id", "corr-404-check"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.service").value("account-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/accounts/ACC999999999999"))
                .andExpect(jsonPath("$.correlationId").value("corr-404-check"));

        // 400 Validation Error check
        String invalidRequest = """
                {
                  "accountType": "SAVINGS",
                  "fullName": "A",
                  "email": "not-an-email",
                  "phone": "123",
                  "dateOfBirth": "2050-01-01",
                  "panNumber": "BADPAN",
                  "aadhaarNumber": "123",
                  "address": "Hi",
                  "initialDeposit": -10
                }
                """;
        mockMvc.perform(post("/api/v1/accounts")
                        .header("X-Correlation-Id", "corr-400-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.service").value("account-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/accounts"))
                .andExpect(jsonPath("$.correlationId").value("corr-400-check"))
                .andExpect(jsonPath("$.validationErrors").isArray());

        // OpenAPI docs check
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("account-service API"));
    }
}
