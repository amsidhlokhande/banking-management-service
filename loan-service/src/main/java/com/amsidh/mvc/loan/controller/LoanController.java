package com.amsidh.mvc.loan.controller;

import com.amsidh.mvc.loan.dto.ApiResponse;
import com.amsidh.mvc.loan.dto.EmiRepaymentRequest;
import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.dto.LoanDetailResponse;
import com.amsidh.mvc.loan.dto.LoanRepaymentDto;
import com.amsidh.mvc.loan.dto.LoanSummaryResponse;
import com.amsidh.mvc.loan.dto.PageResponse;
import com.amsidh.mvc.loan.security.SecurityContextHelper;
import com.amsidh.mvc.loan.service.LoanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for Loan Origination & Servicing (/api/v1/loans).
 */
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = "Loan Application, Disbursement, EMI Repayment, and Foreclosure APIs")
public class LoanController {

    private final LoanService loanService;

    @PostMapping("/apply")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Apply for a Personal, Home, or Car loan")
    public ResponseEntity<ApiResponse<LoanSummaryResponse>> applyForLoan(
            @Valid @RequestBody LoanApplicationRequest request) {
        LoanSummaryResponse response = loanService.applyForLoan(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, "Loan application submitted successfully"));
    }

    @PostMapping("/{loanNumber}/disburse")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER')")
    @Operation(summary = "Disburse an applied loan and publish LOAN_DISBURSED event")
    public ResponseEntity<ApiResponse<LoanSummaryResponse>> disburseLoan(
            @PathVariable String loanNumber) {
        LoanSummaryResponse response = loanService.disburseLoan(loanNumber);
        return ResponseEntity.ok(ApiResponse.ok(response, "Loan disbursed successfully"));
    }

    @PostMapping("/{loanNumber}/repay-emi")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Pay monthly EMI installment for an active disbursed loan")
    public ResponseEntity<ApiResponse<LoanRepaymentDto>> repayEmi(
            @PathVariable String loanNumber,
            @RequestBody(required = false) @Valid EmiRepaymentRequest request) {
        LoanRepaymentDto response = loanService.repayEmi(loanNumber, request);
        return ResponseEntity.ok(ApiResponse.ok(response, "EMI repayment recorded successfully"));
    }

    @PostMapping("/{loanNumber}/foreclose")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Foreclose an active disbursed loan early with applicable foreclosure fee")
    public ResponseEntity<ApiResponse<LoanRepaymentDto>> forecloseLoan(
            @PathVariable String loanNumber) {
        LoanRepaymentDto response = loanService.forecloseLoan(loanNumber);
        return ResponseEntity.ok(ApiResponse.ok(response, "Loan foreclosed successfully"));
    }

    @GetMapping("/{loanNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER', 'CUSTOMER')")
    @Operation(summary = "Get loan details, foreclosure preview, and repayment history")
    public ResponseEntity<ApiResponse<LoanDetailResponse>> getLoanDetails(
            @PathVariable String loanNumber) {
        LoanDetailResponse response = loanService.getLoanDetails(loanNumber);
        SecurityContextHelper.assertOwnerOrStaff(response.customerId());
        return ResponseEntity.ok(ApiResponse.ok(response, "Loan details retrieved successfully"));
    }

    @GetMapping("/account/{accountNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BANK_TELLER', 'LOAN_OFFICER', 'CUSTOMER')")
    @Operation(summary = "List paginated loans linked to a bank account")
    public ResponseEntity<ApiResponse<PageResponse<LoanSummaryResponse>>> getLoansByAccount(
            @PathVariable String accountNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        PageResponse<LoanSummaryResponse> response = loanService.getLoansByAccount(accountNumber, pageRequest);
        return ResponseEntity.ok(ApiResponse.ok(response, "Loans fetched successfully"));
    }
}
