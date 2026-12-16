package com.amsidh.mvc.account.controller;

import com.amsidh.mvc.account.dto.AccountSummaryResponse;
import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.dto.AccountTransactionResponse;
import com.amsidh.mvc.account.dto.AccountValidationResponse;
import com.amsidh.mvc.account.dto.ApiResponse;
import com.amsidh.mvc.account.dto.CreateAccountRequest;
import com.amsidh.mvc.account.dto.DormancySweepResponse;
import com.amsidh.mvc.account.dto.DormancyUpdateRequest;
import com.amsidh.mvc.account.dto.PageResponse;
import com.amsidh.mvc.account.dto.UpdateKycRequest;
import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.security.SecurityContextHelper;
import com.amsidh.mvc.account.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for Customer Bank Accounts, KYC lifecycle, Transactions, Dormancy, and Validation.
 */
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@Validated
@Tag(name = "Accounts & KYC", description = "Core Banking Account, KYC, Transaction, Dormancy, and Validation APIs")
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER')")
    @Operation(summary = "Open a SAVINGS or CURRENT bank account with customer KYC")
    public ResponseEntity<ApiResponse<AccountSummaryResponse>> createAccount(
            @Valid @RequestBody CreateAccountRequest request) {
        AccountSummaryResponse created = accountService.createAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(created, "Account opened successfully"));
    }

    @PutMapping("/{accountNumber}/kyc")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER')")
    @Operation(summary = "Update and validate customer KYC details")
    public ResponseEntity<ApiResponse<AccountSummaryResponse>> updateKyc(
            @PathVariable String accountNumber,
            @Valid @RequestBody UpdateKycRequest request) {
        AccountSummaryResponse updated = accountService.updateKyc(accountNumber, request);
        return ResponseEntity.ok(ApiResponse.ok(updated, "Customer KYC updated successfully"));
    }

    @PostMapping("/{accountNumber}/transactions")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'CUSTOMER')")
    @Operation(summary = "Process a CREDIT or DEBIT transaction with Savings/Current product rules")
    public ResponseEntity<ApiResponse<AccountTransactionResponse>> processTransaction(
            @PathVariable String accountNumber,
            @Valid @RequestBody AccountTransactionRequest request) {
        AccountTransactionResponse txn = accountService.processTransaction(accountNumber, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(txn, "Transaction processed successfully"));
    }

    @PatchMapping("/{accountNumber}/dormancy")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER')")
    @Operation(summary = "Mark an account DORMANT/INACTIVE or reactivate DORMANT to ACTIVE")
    public ResponseEntity<ApiResponse<AccountSummaryResponse>> updateDormancy(
            @PathVariable String accountNumber,
            @Valid @RequestBody DormancyUpdateRequest request) {
        AccountSummaryResponse updated = accountService.updateDormancyStatus(accountNumber, request);
        return ResponseEntity.ok(ApiResponse.ok(updated, "Account status updated successfully"));
    }

    @PostMapping("/dormancy/sweep")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER')")
    @Operation(summary = "Sweep inactive ACTIVE accounts older than threshold days into DORMANT")
    public ResponseEntity<ApiResponse<DormancySweepResponse>> sweepDormantAccounts(
            @RequestParam(defaultValue = "180") @Min(1) int inactiveDays) {
        DormancySweepResponse sweep = accountService.sweepDormantAccounts(inactiveDays);
        return ResponseEntity.ok(ApiResponse.ok(sweep, "Dormancy sweep completed"));
    }

    @GetMapping("/{accountNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Retrieve account, masked KYC, and async-enriched recent transactions")
    public ResponseEntity<ApiResponse<AccountSummaryResponse>> getAccountDetails(
            @PathVariable String accountNumber) {
        AccountSummaryResponse summary = accountService.getAccountDetails(accountNumber);
        SecurityContextHelper.assertOwnerOrStaff(summary.getCustomerId());
        return ResponseEntity.ok(ApiResponse.ok(summary, "Account details fetched successfully"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER', 'CUSTOMER')")
    @Operation(summary = "List bank accounts with optional status filter and pagination")
    public ResponseEntity<ApiResponse<PageResponse<AccountSummaryResponse>>> listAccounts(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<AccountSummaryResponse> accounts = accountService.listAccounts(status, pageable);
        return ResponseEntity.ok(ApiResponse.ok(accounts, "Accounts fetched successfully"));
    }

    @GetMapping("/{accountNumber}/validation")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'KYC_OFFICER', 'SERVICE', 'CUSTOMER')")
    @Operation(summary = "Inter-service validation contract for loan-service and card-service")
    public ResponseEntity<ApiResponse<AccountValidationResponse>> validateAccount(
            @PathVariable String accountNumber) {
        AccountValidationResponse validation = accountService.validateAccount(accountNumber);
        SecurityContextHelper.assertOwnerOrStaff(validation.customerId());
        return ResponseEntity.ok(ApiResponse.ok(validation, "Account validation completed"));
    }
}
