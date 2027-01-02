package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface LivestockEventRepository extends JpaRepository<LivestockEvent, UUID> {

    List<LivestockEvent> findByRequest_IdOrderByCreatedAtAsc(UUID requestId);

    @EntityGraph(attributePaths = {"animal.kind", "animal.breed", "wanted.kind", "wanted.breed"})
    Page<LivestockEvent> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"animal.kind", "animal.breed", "wanted.kind", "wanted.breed"})
    List<LivestockEvent> findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID recipientId, LocalDateTime since);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @Modifying
    @Query("update LivestockEvent e set e.isRead = true where e.recipientId = :recipientId and e.isRead = false")
    void markAllRead(UUID recipientId);
}
