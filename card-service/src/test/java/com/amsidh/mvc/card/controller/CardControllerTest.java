package com.amsidh.mvc.card.controller;

import com.amsidh.mvc.card.dto.CardDetailsResponse;
import com.amsidh.mvc.card.dto.CardResponse;
import com.amsidh.mvc.card.dto.CardTransactionResponse;
import com.amsidh.mvc.card.dto.PageResponse;
import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.entity.TxnStatus;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import com.amsidh.mvc.card.exception.ExternalServiceException;
import com.amsidh.mvc.card.exception.GlobalExceptionHandler;
import com.amsidh.mvc.card.exception.ResourceNotFoundException;
import com.amsidh.mvc.card.filter.TraceabilityMdcFilter;
import com.amsidh.mvc.card.security.SecurityConfig;
import com.amsidh.mvc.card.service.CardService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CardController.class)
@Import({GlobalExceptionHandler.class, TraceabilityMdcFilter.class, SecurityConfig.class})
@ActiveProfiles("test")
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CardService cardService;

    @MockBean
    private Tracer tracer;

    @MockBean
    private JwtDecoder jwtDecoder;

    private static JwtRequestPostProcessor tellerJwt() {
        return jwt().jwt(j -> j.subject("teller1"))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_BANK_TELLER"),
                        new SimpleGrantedAuthority("ROLE_CARD_OFFICER"));
    }

    private static JwtRequestPostProcessor customerJwt(String customerId) {
        return jwt().jwt(j -> j.subject("user-" + customerId).claim("customerId", customerId))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @BeforeEach
    void setUpTracer() {
        Span span = mock(Span.class);
        TraceContext ctx = mock(TraceContext.class);
        when(ctx.traceId()).thenReturn("0af7651916cd43dd8448eb211c80319c");
        when(ctx.spanId()).thenReturn("b7ad6b7169203331");
        when(span.context()).thenReturn(ctx);
        when(tracer.currentSpan()).thenReturn(span);
    }

    @Test
    void issueCard_returns201AndTraceHeaders() throws Exception {
        CardResponse card = sampleCard(1L, CardStatus.INACTIVE, false);
        when(cardService.issueCard(any())).thenReturn(card);

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/v1/cards/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"ACC100001\",\"cardType\":\"DEBIT\",\"cardNetwork\":\"VISA\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_UNAUTHORIZED"));

        // Customer cannot issue cards -> 403
        mockMvc.perform(post("/api/v1/cards/issue")
                        .with(customerJwt("CUST-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"ACC100001\",\"cardType\":\"DEBIT\",\"cardNetwork\":\"VISA\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        mockMvc.perform(post("/api/v1/cards/issue")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-test-201")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC100001",
                                  "cardType": "DEBIT",
                                  "cardNetwork": "VISA"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-Id", "corr-test-201"))
                .andExpect(header().string("X-Trace-Id", "0af7651916cd43dd8448eb211c80319c"))
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void activateAuthorizeLimitsAndQueries_return200() throws Exception {
        CardResponse active = sampleCard(1L, CardStatus.ACTIVE, true);
        CardTransactionResponse txn = new CardTransactionResponse(
                10L, "TXN-123", 1L, "*****0001", CardType.DEBIT,
                "BigBasket", new BigDecimal("1250.00"), TxnStatus.AUTHORIZED, null, Instant.now());

        when(cardService.activateCard(eq(1L), any())).thenReturn(active);
        when(cardService.updateCardStatus(eq(1L), any())).thenReturn(sampleCard(1L, CardStatus.FROZEN, true));
        when(cardService.authorizeTransaction(eq(1L), any())).thenReturn(txn);
        when(cardService.updateCardLimits(eq(1L), any())).thenReturn(active);
        when(cardService.getCardDetails(1L)).thenReturn(new CardDetailsResponse(active, List.of(txn)));
        when(cardService.getCardsByAccount(eq("ACC100001"), any()))
                .thenReturn(PageResponse.from(new PageImpl<>(List.of(active))));

        mockMvc.perform(post("/api/v1/cards/1/activate")
                        .with(customerJwt("CUST-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"4321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(patch("/api/v1/cards/1/status")
                        .with(customerJwt("CUST-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FROZEN\",\"reason\":\"Lost temporarily\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FROZEN"));

        mockMvc.perform(post("/api/v1/cards/1/authorize")
                        .with(customerJwt("CUST-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"merchantName\":\"BigBasket\",\"amount\":1250.00,\"pin\":\"4321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.txnRef").value("TXN-123"));

        mockMvc.perform(patch("/api/v1/cards/1/limits")
                        .with(customerJwt("CUST-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":75000.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        mockMvc.perform(patch("/api/v1/cards/1/limits")
                        .with(tellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":75000.00}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/cards/1")
                        .with(customerJwt("CUST-OTHER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        mockMvc.perform(get("/api/v1/cards/1")
                        .with(customerJwt("CUST-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentTransactions[0].merchantName").value("BigBasket"));

        mockMvc.perform(get("/api/v1/cards/account/ACC100001")
                        .with(customerJwt("CUST-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void errorScenarios_returnExact8KeyCommonErrorResponse() throws Exception {
        // 400 validation error with PIN masked
        mockMvc.perform(post("/api/v1/cards/1/activate")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-400")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errorCode").value("ERR_CARD_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.service").value("card-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/cards/1/activate"))
                .andExpect(jsonPath("$.correlationId").value("corr-400"))
                .andExpect(jsonPath("$.validationErrors[0].rejectedValue").value("***MASKED***"));

        // 404 not found
        when(cardService.getCardDetails(99L))
                .thenThrow(new ResourceNotFoundException("ERR_CARD_NOT_FOUND", "Card not found", "Check ID"));
        mockMvc.perform(get("/api/v1/cards/99").with(tellerJwt()).header("X-Correlation-Id", "corr-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("ERR_CARD_NOT_FOUND"))
                .andExpect(jsonPath("$.correlationId").value("corr-404"));

        // 422 business state error
        when(cardService.updateCardStatus(eq(1L), any()))
                .thenThrow(new BusinessValidationException("ERR_CARD_INVALID_STATE", "Card blocked", "Issue new"));
        mockMvc.perform(patch("/api/v1/cards/1/status")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errorCode").value("ERR_CARD_INVALID_STATE"));

        // 503 external service unavailable
        when(cardService.issueCard(any()))
                .thenThrow(new ExternalServiceException("ERR_ACCOUNT_SERVICE_UNAVAILABLE", "Down", "Retry"));
        mockMvc.perform(post("/api/v1/cards/issue")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-503")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"ACC100001\",\"cardType\":\"DEBIT\",\"cardNetwork\":\"VISA\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_SERVICE_UNAVAILABLE"));
    }

    private CardResponse sampleCard(Long id, CardStatus status, boolean pinSet) {
        return new CardResponse(
                id, "************1234", "1234", "*****0001", "CUST-1",
                CardType.DEBIT, CardNetwork.VISA, status, 12, 2031,
                new BigDecimal("50000.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, null, pinSet, Instant.now(), Instant.now());
    }
}
