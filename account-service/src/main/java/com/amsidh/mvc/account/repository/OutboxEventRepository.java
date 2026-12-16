package com.amsidh.mvc.account.repository;

import com.amsidh.mvc.account.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/**
 * Repository for managing transactional outbox records.
 */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop50ByStatusAndCreatedAtBeforeOrderByIdAsc(String status, Instant createdBefore);

    @Modifying
    @Query("UPDATE OutboxEvent o SET o.status = 'PUBLISHED', o.publishedAt = :publishedAt WHERE o.eventId = :eventId")
    int markPublished(@Param("eventId") String eventId, @Param("publishedAt") Instant publishedAt);

    @Modifying
    @Query("UPDATE OutboxEvent o SET o.retryCount = o.retryCount + 1, " +
            "o.status = CASE WHEN o.retryCount + 1 >= :maxRetries THEN 'FAILED' ELSE o.status END " +
            "WHERE o.eventId = :eventId")
    int recordRetryFailure(@Param("eventId") String eventId, @Param("maxRetries") int maxRetries);
}
