package com.amsidh.mvc.card.controller;

import com.amsidh.mvc.card.dto.ActivateCardRequest;
import com.amsidh.mvc.card.dto.ApiResponse;
import com.amsidh.mvc.card.dto.AuthorizeCardTxnRequest;
import com.amsidh.mvc.card.dto.CardDetailsResponse;
import com.amsidh.mvc.card.dto.CardResponse;
import com.amsidh.mvc.card.dto.CardTransactionResponse;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.PageResponse;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.dto.UpdateCardStatusRequest;
import com.amsidh.mvc.card.security.SecurityContextHelper;
import com.amsidh.mvc.card.service.CardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API controller exposing Debit & Credit card issuance, activation, status governance,
 * limit updates, transaction authorization, and masked inquiry endpoints.
 */
@RestController
@RequestMapping("/api/v1/cards")
@RequiredArgsConstructor
@Tag(name = "Card Lifecycle API", description = "Debit & Credit card issuance, controls, limits, and authorizations")
public class CardController {

    private final CardService cardService;

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER')")
    @Operation(summary = "Issue a new Debit or Credit card after account & KYC validation")
    public ResponseEntity<ApiResponse<CardResponse>> issueCard(@Valid @RequestBody IssueCardRequest request) {
        CardResponse response = cardService.issueCard(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, "Card issued successfully in INACTIVE state"));
    }

    @PostMapping("/{cardId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Activate an INACTIVE card and configure its 4-digit PIN")
    public ResponseEntity<ApiResponse<CardResponse>> activateCard(
            @PathVariable Long cardId,
            @Valid @RequestBody ActivateCardRequest request) {
        CardResponse response = cardService.activateCard(cardId, request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Card activated and PIN configured"));
    }

    @PatchMapping("/{cardId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Freeze, unfreeze, or permanently block a card")
    public ResponseEntity<ApiResponse<CardResponse>> updateCardStatus(
            @PathVariable Long cardId,
            @Valid @RequestBody UpdateCardStatusRequest request) {
        CardResponse response = cardService.updateCardStatus(cardId, request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Card status updated"));
    }

    @PostMapping("/{cardId}/authorize")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Authorize a card spend transaction against limits and account/credit availability")
    public ResponseEntity<ApiResponse<CardTransactionResponse>> authorizeTransaction(
            @PathVariable Long cardId,
            @Valid @RequestBody AuthorizeCardTxnRequest request) {
        CardTransactionResponse response = cardService.authorizeTransaction(cardId, request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Card transaction authorized"));
    }

    @PatchMapping("/{cardId}/limits")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER')")
    @Operation(summary = "Update card daily spend limit and credit limit within product caps")
    public ResponseEntity<ApiResponse<CardResponse>> updateCardLimits(
            @PathVariable Long cardId,
            @Valid @RequestBody UpdateCardLimitsRequest request) {
        CardResponse response = cardService.updateCardLimits(cardId, request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Card limits updated"));
    }

    @GetMapping("/{cardId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Fetch masked card details and recent authorization transactions")
    public ResponseEntity<ApiResponse<CardDetailsResponse>> getCardDetails(@PathVariable Long cardId) {
        CardDetailsResponse response = cardService.getCardDetails(cardId);
        SecurityContextHelper.assertOwnerOrStaff(response.card().customerId());
        return ResponseEntity.ok(ApiResponse.ok(response, "Card details retrieved"));
    }

    @GetMapping("/account/{accountNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CARD_OFFICER', 'CUSTOMER')")
    @Operation(summary = "List paginated cards linked to a bank account")
    public ResponseEntity<ApiResponse<PageResponse<CardResponse>>> getCardsByAccount(
            @PathVariable String accountNumber,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        PageResponse<CardResponse> response = cardService.getCardsByAccount(accountNumber, pageable);
        return ResponseEntity.ok(ApiResponse.ok(response, "Cards retrieved for account"));
    }
}
