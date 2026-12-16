package com.amsidh.mvc.loan.service;

import com.amsidh.mvc.loan.dto.EmiRepaymentRequest;
import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.dto.LoanDetailResponse;
import com.amsidh.mvc.loan.dto.LoanRepaymentDto;
import com.amsidh.mvc.loan.dto.LoanSummaryResponse;
import com.amsidh.mvc.loan.dto.PageResponse;
import org.springframework.data.domain.Pageable;

/**
 * Core orchestration contract for loan origination, disbursement, EMI repayment, and foreclosure.
 */
public interface LoanService {

    LoanSummaryResponse applyForLoan(LoanApplicationRequest request);

    LoanSummaryResponse disburseLoan(String loanNumber);

    LoanRepaymentDto repayEmi(String loanNumber, EmiRepaymentRequest request);

    LoanRepaymentDto forecloseLoan(String loanNumber);

    LoanDetailResponse getLoanDetails(String loanNumber);

    PageResponse<LoanSummaryResponse> getLoansByAccount(String accountNumber, Pageable pageable);
}
