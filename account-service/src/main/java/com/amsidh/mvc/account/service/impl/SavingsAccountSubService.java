package com.amsidh.mvc.account.service.impl;

import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.TransactionType;
import com.amsidh.mvc.account.exception.BusinessValidationException;
import com.amsidh.mvc.account.service.AccountTypePolicySubService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Savings account product policy: minimum balance 1000.00, zero overdraft, 180-day dormancy.
 */
@Service
public class SavingsAccountSubService implements AccountTypePolicySubService {

    private static final BigDecimal MIN_BALANCE = new BigDecimal("1000.00");
    private static final BigDecimal OVERDRAFT_LIMIT = new BigDecimal("0.00");
    private static final int DORMANCY_DAYS = 180;

    @Override
    public AccountType supportedType() {
        return AccountType.SAVINGS;
    }

    @Override
    public BigDecimal minimumBalance() {
        return MIN_BALANCE;
    }

    @Override
    public BigDecimal defaultOverdraftLimit() {
        return OVERDRAFT_LIMIT;
    }

    @Override
    public int dormancyThresholdDays() {
        return DORMANCY_DAYS;
    }

    @Override
    public void validateOpeningDeposit(BigDecimal initialDeposit) {
        BigDecimal scaled = initialDeposit.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(MIN_BALANCE) < 0) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_KYC_OR_STATE_TRANSITION",
                    "Savings account requires a minimum opening deposit of 1000.00",
                    "Provide an initialDeposit of at least 1000.00 for SAVINGS accounts."
            );
        }
    }

    @Override
    public BigDecimal calculateNewBalance(BankAccount account, TransactionType txnType, BigDecimal amount) {
        BigDecimal current = account.getBalance().setScale(2, RoundingMode.HALF_UP);
        BigDecimal delta = amount.setScale(2, RoundingMode.HALF_UP);

        if (txnType == TransactionType.CREDIT) {
            return current.add(delta).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal afterDebit = current.subtract(delta).setScale(2, RoundingMode.HALF_UP);
        BigDecimal floor = account.getMinimumBalance() != null ? account.getMinimumBalance() : MIN_BALANCE;
        if (afterDebit.compareTo(floor) < 0) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_INSUFFICIENT_FUNDS",
                    "Insufficient funds: savings balance cannot drop below minimum balance of " + floor,
                    "Reduce withdrawal amount or deposit additional funds."
            );
        }
        return afterDebit;
    }
}
