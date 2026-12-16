package com.amsidh.mvc.account.service.impl;

import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.TransactionType;
import com.amsidh.mvc.account.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTypePolicySubServiceTest {

    private final SavingsAccountSubService savings = new SavingsAccountSubService();
    private final CurrentAccountSubService current = new CurrentAccountSubService();

    @Test
    void savingsPolicyShouldEnforceMinBalanceAndZeroOverdraft() {
        assertThat(savings.supportedType()).isEqualTo(AccountType.SAVINGS);
        assertThat(savings.minimumBalance()).isEqualByComparingTo("1000.00");
        assertThat(savings.defaultOverdraftLimit()).isEqualByComparingTo("0.00");
        assertThat(savings.dormancyThresholdDays()).isEqualTo(180);

        savings.validateOpeningDeposit(new BigDecimal("1000.00"));
        assertThatThrownBy(() -> savings.validateOpeningDeposit(new BigDecimal("999.99")))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("1000.00");

        BankAccount account = BankAccount.builder()
                .accountType(AccountType.SAVINGS)
                .balance(new BigDecimal("2500.00"))
                .minimumBalance(new BigDecimal("1000.00"))
                .overdraftLimit(BigDecimal.ZERO)
                .build();

        assertThat(savings.calculateNewBalance(account, TransactionType.CREDIT, new BigDecimal("500.005")))
                .isEqualByComparingTo("3000.01");
        assertThat(savings.calculateNewBalance(account, TransactionType.DEBIT, new BigDecimal("1500.00")))
                .isEqualByComparingTo("1000.00");
        assertThatThrownBy(() -> savings.calculateNewBalance(account, TransactionType.DEBIT, new BigDecimal("1500.01")))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("minimum balance");
    }

    @Test
    void currentPolicyShouldAllowOverdraftUpToLimit() {
        assertThat(current.supportedType()).isEqualTo(AccountType.CURRENT);
        assertThat(current.minimumBalance()).isEqualByComparingTo("0.00");
        assertThat(current.defaultOverdraftLimit()).isEqualByComparingTo("50000.00");
        assertThat(current.dormancyThresholdDays()).isEqualTo(90);

        current.validateOpeningDeposit(BigDecimal.ZERO);
        assertThatThrownBy(() -> current.validateOpeningDeposit(new BigDecimal("-1.00")))
                .isInstanceOf(BusinessValidationException.class);

        BankAccount account = BankAccount.builder()
                .accountType(AccountType.CURRENT)
                .balance(new BigDecimal("10000.00"))
                .minimumBalance(BigDecimal.ZERO)
                .overdraftLimit(new BigDecimal("50000.00"))
                .build();

        assertThat(current.calculateNewBalance(account, TransactionType.DEBIT, new BigDecimal("60000.00")))
                .isEqualByComparingTo("-50000.00");
        assertThatThrownBy(() -> current.calculateNewBalance(account, TransactionType.DEBIT, new BigDecimal("60000.01")))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Overdraft limit exceeded");
    }
}
