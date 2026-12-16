package com.amsidh.mvc.card.repository;

import com.amsidh.mvc.card.entity.CardTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link CardTransaction} persistence.
 */
public interface CardTransactionRepository extends JpaRepository<CardTransaction, Long> {

    List<CardTransaction> findTop10ByCardIdOrderByAuthorizedAtDesc(Long cardId);
}
