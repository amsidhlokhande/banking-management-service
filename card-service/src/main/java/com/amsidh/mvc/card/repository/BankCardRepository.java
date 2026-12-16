package com.amsidh.mvc.card.repository;

import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link BankCard} persistence.
 */
public interface BankCardRepository extends JpaRepository<BankCard, Long> {

    Page<BankCard> findByAccountNumber(String accountNumber, Pageable pageable);

    List<BankCard> findByAccountNumberAndCardTypeAndStatus(
            String accountNumber, CardType cardType, CardStatus status);

    boolean existsByCardHash(String cardHash);
}
