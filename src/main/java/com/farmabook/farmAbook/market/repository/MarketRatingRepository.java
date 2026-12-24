package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketRating;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MarketRatingRepository extends JpaRepository<MarketRating, UUID> {

    @EntityGraph(attributePaths = {"buyer"})
    List<MarketRating> findBySeller_UserIdOrderByCreatedAtDesc(UUID sellerId, Pageable pageable);
}
