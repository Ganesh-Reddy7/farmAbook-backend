package com.farmabook.farmAbook.tractor.repository;

import java.time.LocalDate;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TractorActivityRepository extends JpaRepository<TractorActivity, Long> {
    List<TractorActivity> findByFarmerId(Long farmerId);
    List<TractorActivity> findByTractorId(Long tractorId);

    List<TractorActivity> findByFarmerIdAndActivityDateBetween(Long farmerId, LocalDate start, LocalDate end);

    List<TractorActivity> findByFarmerIdAndTractorIdAndActivityDateBetween(
            Long farmerId, Long tractorId, LocalDate start, LocalDate end);

    List<TractorActivity> findByClientId(Long clientId);
    @Query("""
    SELECT a FROM TractorActivity a
    WHERE a.farmer.id = :farmerId
      AND (:year IS NULL OR YEAR(a.activityDate) = :year)
      AND (:month IS NULL OR MONTH(a.activityDate) = :month)
    """)
    List<TractorActivity> findActivitiesFlexible(
            @Param("farmerId") Long farmerId,
            @Param("year") Integer year,
            @Param("month") Integer month
    );

    Optional<TractorActivity> findByBookingId(UUID bookingId);

    Optional<TractorActivity> findByDealId(UUID dealId);
}
