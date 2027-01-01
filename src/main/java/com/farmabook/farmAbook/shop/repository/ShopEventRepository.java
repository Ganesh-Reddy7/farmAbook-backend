package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopEvent;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ShopEventRepository extends JpaRepository<ShopEvent, UUID> {

    List<ShopEvent> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    @EntityGraph(attributePaths = "shop")
    Page<ShopEvent> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = "shop")
    List<ShopEvent> findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID recipientId, LocalDateTime since);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @Modifying
    @Query("update ShopEvent e set e.isRead = true where e.recipientId = :recipientId and e.isRead = false")
    void markAllRead(UUID recipientId);
}
