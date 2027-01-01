package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ServiceEventRepository extends JpaRepository<ServiceEvent, UUID> {

    /** The history, without the notices about the weather. */
    @Query("select e from ServiceEvent e where e.booking.id = :bookingId and e.type <> 'WEATHER' order by e.createdAt")
    List<ServiceEvent> findSteps(UUID bookingId);

    @EntityGraph(attributePaths = {"booking.work", "booking.offering", "offering.type"})
    Page<ServiceEvent> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"booking.work", "booking.offering", "offering.type"})
    List<ServiceEvent> findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID recipientId, LocalDateTime since);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @Modifying
    @Query("update ServiceEvent e set e.isRead = true where e.recipientId = :recipientId and e.isRead = false")
    void markAllRead(UUID recipientId);
}
