package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface StorageEventRepository extends JpaRepository<StorageEvent, UUID> {

    List<StorageEvent> findByBooking_IdOrderByCreatedAtAsc(UUID bookingId);

    @EntityGraph(attributePaths = {"booking", "storage"})
    Page<StorageEvent> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"booking", "storage"})
    List<StorageEvent> findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID recipientId, LocalDateTime since);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @Modifying
    @Query("update StorageEvent e set e.isRead = true where e.recipientId = :recipientId and e.isRead = false")
    void markAllRead(UUID recipientId);
}
