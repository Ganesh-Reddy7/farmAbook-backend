package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketProfile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface MarketProfileRepository extends JpaRepository<MarketProfile, UUID> {

    /** Adds in the database, so ratings given at the same moment all count. */
    @Modifying
    @Query("update MarketProfile p set p.ratingTotal = p.ratingTotal + :stars, p.ratingCount = p.ratingCount + 1 where p.userId = :userId")
    void addRating(@Param("userId") UUID userId, @Param("stars") int stars);
}
