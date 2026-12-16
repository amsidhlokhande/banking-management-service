package com.amsidh.mvc.account.repository;

import com.amsidh.mvc.account.entity.CustomerKyc;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link CustomerKyc} identity uniqueness and compliance lookups.
 */
public interface CustomerKycRepository extends JpaRepository<CustomerKyc, Long> {

    boolean existsByPanNumberIgnoreCase(String panNumber);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndBankAccountAccountNumberNot(String email, String accountNumber);
}
