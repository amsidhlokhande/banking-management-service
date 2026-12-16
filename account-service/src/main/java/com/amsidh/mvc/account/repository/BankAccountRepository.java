package com.amsidh.mvc.account.repository;

import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.entity.BankAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link BankAccount} persistence and dormancy queries.
 */
public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    @EntityGraph(attributePaths = "customerKyc")
    Optional<BankAccount> findWithKycByAccountNumber(String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "customerKyc")
    Optional<BankAccount> findWithKycForUpdateByAccountNumber(String accountNumber);

    Optional<BankAccount> findByAccountNumber(String accountNumber);

    @EntityGraph(attributePaths = "customerKyc")
    Page<BankAccount> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = "customerKyc")
    Page<BankAccount> findByStatus(AccountStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "customerKyc")
    Page<BankAccount> findByCustomerKycCustomerId(String customerId, Pageable pageable);

    @EntityGraph(attributePaths = "customerKyc")
    Page<BankAccount> findByCustomerKycCustomerIdAndStatus(String customerId, AccountStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "customerKyc")
    List<BankAccount> findByStatusAndLastActivityAtBefore(AccountStatus status, Instant cutoff);

    boolean existsByAccountNumber(String accountNumber);

    @Modifying
    @Query("UPDATE BankAccount a SET a.lastActivityAt = :activityAt " +
            "WHERE a.accountNumber = :accountNumber " +
            "AND (a.lastActivityAt IS NULL OR a.lastActivityAt < :activityAt)")
    int refreshLastActivityAt(@Param("accountNumber") String accountNumber,
                              @Param("activityAt") Instant activityAt);
}
