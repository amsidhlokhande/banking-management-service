package com.amsidh.mvc.account.repository;

import com.amsidh.mvc.account.entity.AccountTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository for {@link AccountTransaction} ledger history.
 */
public interface AccountTransactionRepository extends JpaRepository<AccountTransaction, Long> {

    List<AccountTransaction> findTop10ByAccountNumberOrderByTxnTimestampDesc(String accountNumber);

    boolean existsByTransactionRef(String transactionRef);
}
