package com.amsidh.mvc.loan.repository;

import com.amsidh.mvc.loan.entity.LoanRepayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoanRepaymentRepository extends JpaRepository<LoanRepayment, Long> {

    List<LoanRepayment> findByLoanNumberOrderByInstallmentNumberAsc(String loanNumber);
}
