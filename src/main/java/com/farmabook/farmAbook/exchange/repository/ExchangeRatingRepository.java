package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeRating;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ExchangeRatingRepository extends JpaRepository<ExchangeRating, UUID> {

    boolean existsByDealIdAndByOwner(UUID dealId, boolean byOwner);

    List<ExchangeRating> findByDealIdOrderByCreatedAt(UUID dealId);

    List<ExchangeRating> findTop10ByRatedIdOrderByCreatedAtDesc(UUID ratedId);

    interface Average {
        Double getStars();

        long getCount();
    }

    @Query("select avg(r.stars) as stars, count(r) as count from ExchangeRating r where r.ratedId = :userId")
    Average findAverage(UUID userId);
}
