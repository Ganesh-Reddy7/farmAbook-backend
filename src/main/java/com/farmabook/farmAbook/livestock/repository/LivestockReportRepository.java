package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockReport;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LivestockReportRepository extends JpaRepository<LivestockReport, UUID> {

    boolean existsByAnimalIdAndReporterId(UUID animalId, UUID reporterId);

    boolean existsByWantedIdAndReporterId(UUID wantedId, UUID reporterId);

    List<LivestockReport> findByAnimalIdInAndIsHandledFalseOrderByCreatedAt(Collection<UUID> animalIds);

    List<LivestockReport> findByWantedIdInAndIsHandledFalseOrderByCreatedAt(Collection<UUID> wantedIds);

    @Query("select count(distinct coalesce(r.animalId, r.wantedId)) from LivestockReport r where r.isHandled = false")
    long countReported();

    @Modifying
    @Query("""
            update LivestockReport r set r.isHandled = true
            where (r.animalId = :listingId or r.wantedId = :listingId) and r.isHandled = false""")
    void markHandled(UUID listingId);
}
