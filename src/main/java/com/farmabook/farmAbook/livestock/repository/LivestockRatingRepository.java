package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockRating;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface LivestockRatingRepository extends JpaRepository<LivestockRating, UUID> {

    boolean existsByRequestIdAndBySeller(UUID requestId, boolean bySeller);

    List<LivestockRating> findByRequestIdOrderByCreatedAt(UUID requestId);

    List<LivestockRating> findTop10ByRatedIdOrderByCreatedAtDesc(UUID ratedId);

    interface Average {
        Double getStars();

        long getCount();
    }

    @Query("select avg(r.stars) as stars, count(r) as count from LivestockRating r where r.ratedId = :userId")
    Average findAverage(UUID userId);
}
