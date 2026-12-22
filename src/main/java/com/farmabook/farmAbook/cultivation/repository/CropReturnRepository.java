package com.farmabook.farmAbook.cultivation.repository;

import com.farmabook.farmAbook.cultivation.entity.CropReturn;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CropReturnRepository extends JpaRepository<CropReturn, Long> {

    Optional<CropReturn> findByReturnId(UUID returnId);

    List<CropReturn> findByCropCycle_CycleIdAndIsActiveTrueOrderByReturnDateDesc(UUID cycleId);

    @Query("""
            SELECT r FROM CropReturn r JOIN FETCH r.cropCycle c JOIN FETCH c.crop JOIN FETCH c.parcel p
            WHERE p.farmer.farmerId = :farmerId AND r.isActive = true AND r.returnDate BETWEEN :start AND :end
            ORDER BY r.returnDate DESC""")
    List<CropReturn> findForFarmer(@Param("farmerId") UUID farmerId,
                                   @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0) AS amount, COALESCE(SUM(r.quantity), 0) AS quantity
            FROM CropReturn r WHERE r.cropCycle.cycleId = :cycleId AND r.isActive = true""")
    Totals sumByCycle(@Param("cycleId") UUID cycleId);

    @Query("""
            SELECT r.returnDate AS onDate, SUM(r.amount) AS amount, SUM(r.quantity) AS quantity
            FROM CropReturn r
            WHERE r.cropCycle.parcel.farmer.farmerId = :farmerId AND r.isActive = true
              AND r.returnDate BETWEEN :start AND :end
            GROUP BY r.returnDate""")
    List<DailyTotals> sumByDate(@Param("farmerId") UUID farmerId,
                                @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            SELECT r.cropCycle.crop.id AS cropId, SUM(r.amount) AS amount, SUM(r.quantity) AS quantity
            FROM CropReturn r
            WHERE r.cropCycle.parcel.farmer.farmerId = :farmerId AND r.isActive = true
              AND r.returnDate BETWEEN :start AND :end
            GROUP BY r.cropCycle.crop.id""")
    List<CropTotals> sumByCrop(@Param("farmerId") UUID farmerId,
                               @Param("start") LocalDate start, @Param("end") LocalDate end);

    interface Totals {
        BigDecimal getAmount();
        BigDecimal getQuantity();
    }

    interface DailyTotals extends Totals {
        LocalDate getOnDate();
    }

    interface CropTotals extends Totals {
        UUID getCropId();
    }
}
