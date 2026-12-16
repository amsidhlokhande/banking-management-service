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
 * Current account product policy: minimum balance 0.00, 50000.00 overdraft limit, 90-day dormancy.
 */
@Service
public class CurrentAccountSubService implements AccountTypePolicySubService {

    private static final BigDecimal MIN_BALANCE = new BigDecimal("0.00");
    private static final BigDecimal DEFAULT_OVERDRAFT = new BigDecimal("50000.00");
    private static final int DORMANCY_DAYS = 90;

    @Override
    public AccountType supportedType() {
        return AccountType.CURRENT;
    }

    @Override
    public BigDecimal minimumBalance() {
        return MIN_BALANCE;
    }

    @Override
    public BigDecimal defaultOverdraftLimit() {
        return DEFAULT_OVERDRAFT;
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
                    "Current account opening deposit cannot be negative",
                    "Provide an initialDeposit of 0.00 or higher."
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
        BigDecimal overdraft = account.getOverdraftLimit() != null ? account.getOverdraftLimit() : DEFAULT_OVERDRAFT;
        BigDecimal floor = overdraft.negate();
        if (afterDebit.compareTo(floor) < 0) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_INSUFFICIENT_FUNDS",
                    "Overdraft limit exceeded: maximum allowed negative balance is " + floor,
                    "Reduce debit amount within available balance plus overdraft limit."
            );
        }
        return afterDebit;
    }
}
