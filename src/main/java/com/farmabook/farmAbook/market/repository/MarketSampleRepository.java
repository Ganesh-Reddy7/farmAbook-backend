package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketSample;
import com.farmabook.farmAbook.market.enums.SampleStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Collection;

public interface MarketSampleRepository extends JpaRepository<MarketSample, UUID> {

    @EntityGraph(attributePaths = {"buyer", "listing.seller", "listing.crop", "listing.district", "listing.state"})
    Page<MarketSample> findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(
            UUID buyerId, Collection<SampleStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"buyer", "listing.seller", "listing.crop", "listing.district", "listing.state"})
    Page<MarketSample> findByListing_Seller_UserIdAndStatusInOrderByCreatedAtDesc(
            UUID sellerId, Collection<SampleStatus> statuses, Pageable pageable);

    boolean existsByListing_IdAndBuyer_UserIdAndStatus(UUID listingId, UUID buyerId, SampleStatus status);
}
