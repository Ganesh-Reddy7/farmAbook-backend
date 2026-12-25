package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketNotification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface MarketNotificationRepository extends JpaRepository<MarketNotification, UUID> {

    @EntityGraph(attributePaths = {"crop"})
    Page<MarketNotification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    long countByUserIdAndIsReadFalse(UUID userId);

    @Modifying
    @Query("update MarketNotification n set n.isRead = true where n.userId = :userId and n.isRead = false")
    void markAllRead(@Param("userId") UUID userId);
}
