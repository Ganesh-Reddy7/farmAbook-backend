package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopReport;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShopReportRepository extends JpaRepository<ShopReport, UUID> {

    boolean existsByProductIdAndReporterId(UUID productId, UUID reporterId);

    List<ShopReport> findByProductIdInAndIsHandledFalseOrderByCreatedAt(Collection<UUID> productIds);

    @Modifying(flushAutomatically = true)
    @Query("update ShopReport r set r.isHandled = true where r.productId = :productId and r.isHandled = false")
    void markHandled(UUID productId);

    @Query("select count(distinct r.productId) from ShopReport r where r.isHandled = false")
    long countReportedProducts();
}
