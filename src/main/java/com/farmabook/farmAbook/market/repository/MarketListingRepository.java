package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.enums.InspectionStatus;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MarketListingRepository extends JpaRepository<MarketListing, UUID>, JpaSpecificationExecutor<MarketListing> {

    @Override
    @EntityGraph(attributePaths = {"seller", "crop", "district", "state"})
    Page<MarketListing> findAll(Specification<MarketListing> filter, Pageable pageable);

    /** Keeps the rows until the transaction ends, so two orders cannot sell the same crop. Always the same order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from MarketListing l where l.id in :ids order by l.id")
    List<MarketListing> lockAll(@Param("ids") Collection<UUID> ids);

    /** Listings a bulk order can be filled from, cheapest first. */
    @EntityGraph(attributePaths = {"seller", "crop", "district", "state"})
    @Query("""
            select l from MarketListing l
            where l.crop.id = :cropId and l.state.id = :stateId and l.status = 'ACTIVE' and l.quantity > 0
              and l.grade in :grades and l.seller.userId <> :userId
              and (:anyDistrict = true or l.district.id = :districtId)
            order by l.price, l.createdAt""")
    List<MarketListing> findForQuote(@Param("cropId") UUID cropId, @Param("stateId") UUID stateId,
                                     @Param("anyDistrict") boolean anyDistrict, @Param("districtId") UUID districtId,
                                     @Param("grades") Collection<QualityGrade> grades, @Param("userId") UUID userId,
                                     Pageable pageable);

    interface CropAvailability {
        UUID getCropId();
        long getFarmers();
        BigDecimal getQuantity();
        BigDecimal getLowest();
        BigDecimal getAverage();
        BigDecimal getHighest();
    }

    @Query(nativeQuery = true, value = """
            SELECT crop_id AS "cropId", count(DISTINCT seller_id) AS "farmers", sum(quantity) AS "quantity",
                   min(price) AS "lowest", sum(price * quantity) / sum(quantity) AS "average", max(price) AS "highest"
            FROM market_listings
            WHERE status = 'ACTIVE' AND quantity > 0 AND seller_id <> :userId
              AND (CAST(:stateId AS uuid) IS NULL OR state_id = CAST(:stateId AS uuid))
              AND (CAST(:districtId AS uuid) IS NULL OR district_id = CAST(:districtId AS uuid))
            GROUP BY crop_id
            ORDER BY sum(quantity) DESC
            LIMIT 200""")
    List<CropAvailability> findAvailability(@Param("userId") UUID userId, @Param("stateId") UUID stateId,
                                            @Param("districtId") UUID districtId);

    @Query("select count(l) from MarketListing l where l.seller.userId = :userId and l.status = 'ACTIVE' and l.quantity > 0")
    long countOnSale(@Param("userId") UUID userId);

    interface PriceFigures {
        long getSamples();
        BigDecimal getLow();
        BigDecimal getMiddle();
        BigDecimal getHigh();
    }

    @Query(nativeQuery = true, value = """
            SELECT count(*) AS "samples", min(price) AS "low", max(price) AS "high",
                   CAST(percentile_cont(0.5) WITHIN GROUP (ORDER BY price) AS numeric) AS "middle"
            FROM market_listings
            WHERE status = 'ACTIVE' AND quantity > 0 AND crop_id = :cropId
              AND (CAST(:stateId AS uuid) IS NULL OR state_id = CAST(:stateId AS uuid))""")
    PriceFigures findListingPrices(@Param("cropId") UUID cropId, @Param("stateId") UUID stateId);

    @Query(nativeQuery = true, value = """
            SELECT count(*) AS "samples", min(i.price) AS "low", max(i.price) AS "high",
                   CAST(percentile_cont(0.5) WITHIN GROUP (ORDER BY i.price) AS numeric) AS "middle"
            FROM market_order_items i JOIN market_orders o ON o.id = i.order_id
            WHERE i.status = 'DELIVERED' AND o.crop_id = :cropId AND o.created_at >= :since
              AND (CAST(:stateId AS uuid) IS NULL OR o.state_id = CAST(:stateId AS uuid))""")
    PriceFigures findSalePrices(@Param("cropId") UUID cropId, @Param("stateId") UUID stateId,
                                @Param("since") LocalDateTime since);

    @EntityGraph(attributePaths = {"seller", "crop", "district", "state"})
    List<MarketListing> findByInspectionStatusOrderByUpdatedAtAsc(InspectionStatus status, Pageable pageable);

    long countByInspectionStatus(InspectionStatus status);

    long countByStatusAndQuantityGreaterThan(ListingStatus status, BigDecimal quantity);
}
