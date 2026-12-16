package com.amsidh.mvc.loan.repository;

import com.amsidh.mvc.loan.entity.LoanApplication;
import com.amsidh.mvc.loan.entity.LoanStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {

    Optional<LoanApplication> findByLoanNumber(String loanNumber);

    Page<LoanApplication> findByAccountNumber(String accountNumber, Pageable pageable);

    List<LoanApplication> findByAccountNumberAndStatusIn(String accountNumber, Collection<LoanStatus> statuses);
}
