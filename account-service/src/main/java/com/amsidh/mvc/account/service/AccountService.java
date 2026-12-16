package com.amsidh.mvc.account.service;

import com.amsidh.mvc.account.dto.AccountSummaryResponse;
import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.dto.AccountTransactionResponse;
import com.amsidh.mvc.account.dto.AccountValidationResponse;
import com.amsidh.mvc.account.dto.CreateAccountRequest;
import com.amsidh.mvc.account.dto.DormancySweepResponse;
import com.amsidh.mvc.account.dto.DormancyUpdateRequest;
import com.amsidh.mvc.account.dto.PageResponse;
import com.amsidh.mvc.account.dto.UpdateKycRequest;
import com.amsidh.mvc.account.entity.AccountStatus;
import org.springframework.data.domain.Pageable;

/**
 * Primary service contract for bank account lifecycle, KYC, transactions, dormancy, and validation.
 */
public interface AccountService {

    AccountSummaryResponse createAccount(CreateAccountRequest request);

    AccountSummaryResponse updateKyc(String accountNumber, UpdateKycRequest request);

    AccountTransactionResponse processTransaction(String accountNumber, AccountTransactionRequest request);

    AccountSummaryResponse updateDormancyStatus(String accountNumber, DormancyUpdateRequest request);

    DormancySweepResponse sweepDormantAccounts(int inactiveDays);

    AccountSummaryResponse getAccountDetails(String accountNumber);

    PageResponse<AccountSummaryResponse> listAccounts(AccountStatus status, Pageable pageable);

    AccountValidationResponse validateAccount(String accountNumber);

    void recordActivity(String accountNumber);
}
