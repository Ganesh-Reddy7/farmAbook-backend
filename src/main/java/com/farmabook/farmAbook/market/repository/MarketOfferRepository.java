package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketOffer;
import com.farmabook.farmAbook.market.enums.OfferStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface MarketOfferRepository extends JpaRepository<MarketOffer, UUID> {

    @EntityGraph(attributePaths = {"buyer", "listing.seller", "listing.crop", "listing.district", "listing.state"})
    Page<MarketOffer> findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(
            UUID buyerId, Collection<OfferStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"buyer", "listing.seller", "listing.crop", "listing.district", "listing.state"})
    Page<MarketOffer> findByListing_Seller_UserIdAndStatusInOrderByCreatedAtDesc(
            UUID sellerId, Collection<OfferStatus> statuses, Pageable pageable);

    boolean existsByListing_IdAndBuyer_UserIdAndStatusIn(UUID listingId, UUID buyerId, Collection<OfferStatus> statuses);

    /** New offers wait for the farmer, counter offers for the buyer. */
    @Query("""
            select count(o) from MarketOffer o
            where o.expiresAt > :now and ((o.status = 'PENDING' and o.listing.seller.userId = :userId)
               or (o.status = 'COUNTERED' and o.buyer.userId = :userId))""")
    long countToAnswer(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MarketOffer o where o.id = :id")
    Optional<MarketOffer> lock(@Param("id") UUID id);

    @Modifying
    @Query("""
            update MarketOffer o set o.status = 'EXPIRED', o.updatedAt = :now
            where o.status in ('PENDING', 'COUNTERED') and o.expiresAt < :now""")
    int expire(@Param("now") LocalDateTime now);
}
