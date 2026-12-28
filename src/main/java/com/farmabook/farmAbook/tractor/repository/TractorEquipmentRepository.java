package com.farmabook.farmAbook.tractor.repository;

import com.farmabook.farmAbook.tractor.entity.TractorEquipment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface TractorEquipmentRepository extends JpaRepository<TractorEquipment, UUID> {

    List<TractorEquipment> findByFarmer_IdAndIsActiveTrueOrderByCreatedAt(Long farmerId);

    @Query("""
            select a.equipment.id as equipmentId, count(a) as jobs,
                   sum(case when a.tractor is null then 1 else 0 end) as rentals,
                   sum(coalesce(a.acresWorked, 0.0)) as acres,
                   sum(coalesce(a.amountEarned, 0.0)) as returns, sum(coalesce(a.amountPaid, 0.0)) as received,
                   count(a.fuelLitres) as fuelJobs, sum(coalesce(a.fuelCost, 0)) as fuelCost
            from TractorActivity a
            where a.farmer.id = :farmerId and a.equipment is not null
            group by a.equipment.id""")
    List<Work> sumWork(@Param("farmerId") Long farmerId);

    @Query("""
            select e.equipment.id as equipmentId, sum(coalesce(e.cost, 0.0)) as cost
            from TractorExpense e
            where e.farmer.id = :farmerId and e.equipment is not null
            group by e.equipment.id""")
    List<Cost> sumCosts(@Param("farmerId") Long farmerId);

    interface Work {
        UUID getEquipmentId();
        long getJobs();
        long getRentals();
        double getAcres();
        double getReturns();
        double getReceived();
        long getFuelJobs();
        BigDecimal getFuelCost();
    }

    interface Cost {
        UUID getEquipmentId();
        double getCost();
    }
}
