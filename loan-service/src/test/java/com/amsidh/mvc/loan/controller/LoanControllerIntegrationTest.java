package com.amsidh.mvc.loan.controller;

import com.amsidh.mvc.loan.client.AccountServiceClient;
import com.amsidh.mvc.loan.dto.AccountValidationDto;
import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.exception.ExternalServiceException;
import com.amsidh.mvc.loan.filter.TraceabilityMdcFilter;
import com.amsidh.mvc.loan.messaging.LoanEventProducer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoanControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccountServiceClient accountServiceClient;

    @MockBean
    private LoanEventProducer loanEventProducer;

    private static JwtRequestPostProcessor tellerJwt() {
        return jwt().jwt(j -> j.subject("teller1"))
                .authorities(new SimpleGrantedAuthority("ROLE_BANK_TELLER"));
    }

    private static JwtRequestPostProcessor customerJwt(String customerId) {
        return jwt().jwt(j -> j.subject("user-" + customerId).claim("customerId", customerId))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @Test
    void shouldExecuteFullLoanLifecycleEndToEnd() throws Exception {
        when(accountServiceClient.validateAccount("ACC-777001")).thenReturn(AccountValidationDto.builder()
                .accountNumber("ACC-777001")
                .customerId("CUST-777")
                .accountType("SAVINGS")
                .status("ACTIVE")
                .kycStatus("VERIFIED")
                .eligibleForLoan(true)
                .balance(new BigDecimal("250000.00"))
                .build());

        LoanApplicationRequest request = LoanApplicationRequest.builder()
                .accountNumber("ACC-777001")
                .customerId("CUST-777")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("120000.00"))
                .tenureMonths(12)
                .build();

        // 0. Unauthenticated request -> 401
        mockMvc.perform(post("/api/v1/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_UNAUTHORIZED"));

        // 1. Apply as owner CUST-777 -> 201 Created
        MvcResult applyResult = mockMvc.perform(post("/api/v1/loans/apply")
                        .with(customerJwt("CUST-777"))
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-int-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-int-001"))
                .andExpect(header().exists(TraceabilityMdcFilter.TRACE_HEADER))
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andReturn();

        JsonNode applyJson = objectMapper.readTree(applyResult.getResponse().getContentAsString());
        String loanNumber = applyJson.path("data").path("loanNumber").asText();
        assertThat(loanNumber).startsWith("LN-");

        // 2a. Customer cannot disburse own loan -> 403 Forbidden
        mockMvc.perform(post("/api/v1/loans/{loanNumber}/disburse", loanNumber)
                        .with(customerJwt("CUST-777")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        // 2b. Teller Disburses -> 200 OK
        mockMvc.perform(post("/api/v1/loans/{loanNumber}/disburse", loanNumber)
                        .with(tellerJwt())
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-int-002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISBURSED"));

        // 3. Owner Repays EMI -> 200 OK
        mockMvc.perform(post("/api/v1/loans/{loanNumber}/repay-emi", loanNumber)
                        .with(customerJwt("CUST-777"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentChannel\":\"UPI\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.repaymentType").value("EMI"))
                .andExpect(jsonPath("$.data.installmentNumber").value(1));

        // 4a. Different Customer cannot read someone else's loan -> 403 Forbidden
        mockMvc.perform(get("/api/v1/loans/{loanNumber}", loanNumber)
                        .with(customerJwt("CUST-OTHER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        // 4b. Get Details as Owner -> 200 OK (Async CompletableFuture repayment fetch)
        mockMvc.perform(get("/api/v1/loans/{loanNumber}", loanNumber)
                        .with(customerJwt("CUST-777")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loanNumber").value(loanNumber))
                .andExpect(jsonPath("$.data.remainingEmis").value(11))
                .andExpect(jsonPath("$.data.repayments.length()").value(1));

        // 5. Foreclose as Owner -> 200 OK
        mockMvc.perform(post("/api/v1/loans/{loanNumber}/foreclose", loanNumber)
                        .with(customerJwt("CUST-777")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.repaymentType").value("FORECLOSURE"));

        // 6. Attempt second foreclosure on CLOSED loan -> 422
        mockMvc.perform(post("/api/v1/loans/{loanNumber}/foreclose", loanNumber)
                        .with(customerJwt("CUST-777")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ERR_LOAN_INVALID_STATE"));

        // 7a. Different customer cannot list ACC-777001 loans -> 403
        mockMvc.perform(get("/api/v1/loans/account/{accountNumber}", "ACC-777001")
                        .with(customerJwt("CUST-OTHER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        // 7b. Paginated list by account as owner -> 200 OK
        mockMvc.perform(get("/api/v1/loans/account/{accountNumber}", "ACC-777001")
                        .with(customerJwt("CUST-777"))
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].status").value("CLOSED"));
    }

    @Test
    void shouldReturnStandard8KeyErrorEnvelopeFor400_404_422_503() throws Exception {
        // 400 Validation Error
        mockMvc.perform(post("/api/v1/loans/apply")
                        .with(tellerJwt())
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-err-400")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"\",\"principalAmount\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errorCode").value("ERR_LOAN_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.service").value("loan-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/loans/apply"))
                .andExpect(jsonPath("$.correlationId").value("corr-err-400"))
                .andExpect(jsonPath("$.validationErrors").isArray());

        // 404 Not Found
        mockMvc.perform(get("/api/v1/loans/LN-DOES-NOT-EXIST")
                        .with(tellerJwt())
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-err-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.errorCode").value("ERR_LOAN_NOT_FOUND"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.service").value("loan-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/loans/LN-DOES-NOT-EXIST"))
                .andExpect(jsonPath("$.correlationId").value("corr-err-404"));

        // 422 Ineligible Account
        doThrow(new BusinessValidationException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "ERR_ACCOUNT_INELIGIBLE",
                "Account is dormant",
                "Activate account first"
        )).when(accountServiceClient).validateAccount(anyString());

        LoanApplicationRequest validPayload = LoanApplicationRequest.builder()
                .accountNumber("ACC-DORMANT")
                .customerId("CUST-1")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("50000.00"))
                .tenureMonths(12)
                .build();

        mockMvc.perform(post("/api/v1/loans/apply")
                        .with(tellerJwt())
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-err-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validPayload)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_INELIGIBLE"))
                .andExpect(jsonPath("$.correlationId").value("corr-err-422"));

        // 503 Account-service unavailable
        doThrow(new ExternalServiceException(
                "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                "Account service down",
                "Retry later"
        )).when(accountServiceClient).validateAccount(anyString());

        mockMvc.perform(post("/api/v1/loans/apply")
                        .with(tellerJwt())
                        .header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-err-503")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validPayload)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.correlationId").value("corr-err-503"));
    }
}
