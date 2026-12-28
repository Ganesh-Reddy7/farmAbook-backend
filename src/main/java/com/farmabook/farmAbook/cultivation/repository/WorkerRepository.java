package com.farmabook.farmAbook.cultivation.repository;

import com.farmabook.farmAbook.cultivation.entity.Worker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkerRepository extends JpaRepository<Worker, Long> {
    List<Worker> findByInvestmentId(Long investmentId);

    List<Worker> findByInvestment_InvestmentId(UUID investmentId);

    /** All workers of a farmer, without those of deleted expenses. */
    @Query("select w from Worker w join fetch w.investment i where i.farmer.farmerId = :farmerId and i.isActive = true")
    List<Worker> findForFarmer(@Param("farmerId") UUID farmerId);

    Optional<Worker> findByWorkerId(UUID workerId);
}
