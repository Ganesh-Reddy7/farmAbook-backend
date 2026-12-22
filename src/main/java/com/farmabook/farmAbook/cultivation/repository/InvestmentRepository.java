package com.farmabook.farmAbook.cultivation.repository;

import com.farmabook.farmAbook.cultivation.entity.Investment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;


@Repository
public interface InvestmentRepository extends JpaRepository<Investment, Long> {
    List<Investment> findByFarmerId(Long farmerId);

    List<Investment> findByFarmerIdAndDateBetween(Long farmerId, LocalDate startDate, LocalDate endDate);

    List<Investment> findByDateBetween(LocalDate startDate, LocalDate endDate);

    List<Investment> findByCropId(Long cropId);

    List<Investment> findByCropIdAndFarmerIdAndDateBetween(
            Long cropId, Long farmerId, LocalDate start, LocalDate end);

    Optional<Investment> findByInvestmentId(UUID investmentId);

    List<Investment> findByCropCycle_CycleIdAndIsActiveTrue(UUID cycleId);

    List<Investment> findByFarmer_FarmerIdAndIsActiveTrue(UUID farmerId);

    List<Investment> findByFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(
            UUID farmerId, LocalDate start, LocalDate end);

    List<Investment> findByDateBetweenAndIsActiveTrue(LocalDate start, LocalDate end);

    List<Investment> findByCropCycle_CycleIdAndFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(
            UUID cycleId, UUID farmerId, LocalDate start, LocalDate end);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Investment i WHERE i.cropCycle.cycleId = :cycleId AND i.isActive = true")
    BigDecimal sumByCropCycle_CycleId(@Param("cycleId") UUID cycleId);


}
