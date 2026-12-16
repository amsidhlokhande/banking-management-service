package com.amsidh.mvc.account.service;

import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.TransactionType;

import java.math.BigDecimal;

/**
 * Product-specific account policy contract implemented by Savings and Current sub-services.
 */
public interface AccountTypePolicySubService {

    AccountType supportedType();

    BigDecimal minimumBalance();

    BigDecimal defaultOverdraftLimit();

    int dormancyThresholdDays();

    void validateOpeningDeposit(BigDecimal initialDeposit);

    BigDecimal calculateNewBalance(BankAccount account, TransactionType txnType, BigDecimal amount);
}
