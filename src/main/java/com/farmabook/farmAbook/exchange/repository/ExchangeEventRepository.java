package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ExchangeEventRepository extends JpaRepository<ExchangeEvent, UUID> {

    List<ExchangeEvent> findByDeal_IdOrderByCreatedAtAsc(UUID dealId);

    @EntityGraph(attributePaths = {"deal", "item"})
    Page<ExchangeEvent> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"deal", "item"})
    List<ExchangeEvent> findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID recipientId, LocalDateTime since);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @Modifying
    @Query("update ExchangeEvent e set e.isRead = true where e.recipientId = :recipientId and e.isRead = false")
    void markAllRead(UUID recipientId);
}
