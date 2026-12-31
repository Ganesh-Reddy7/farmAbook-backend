package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeReport;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExchangeReportRepository extends JpaRepository<ExchangeReport, UUID> {

    boolean existsByItemIdAndReporterId(UUID itemId, UUID reporterId);

    List<ExchangeReport> findByItemIdInAndIsHandledFalseOrderByCreatedAt(Collection<UUID> itemIds);

    @Query("select count(distinct r.itemId) from ExchangeReport r where r.isHandled = false")
    long countReportedItems();

    @Modifying
    @Query("update ExchangeReport r set r.isHandled = true where r.itemId = :itemId and r.isHandled = false")
    void markHandled(UUID itemId);
}
