package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketInspection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface MarketInspectionRepository extends JpaRepository<MarketInspection, UUID> {

    /** Newest first. Null for the inspector or the result means all. */
    @EntityGraph(attributePaths = {"listing.crop", "listing.village", "listing.district", "listing.state", "listing.seller"})
    @Query("""
            select i from MarketInspection i
            where (:inspectorId is null or i.inspectorId = :inspectorId) and (:passed is null or i.passed = :passed)
            order by i.inspectedAt desc, i.id""")
    Page<MarketInspection> findDone(@Param("inspectorId") UUID inspectorId, @Param("passed") Boolean passed,
                                    Pageable pageable);
}
