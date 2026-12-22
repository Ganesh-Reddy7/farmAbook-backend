package com.farmabook.farmAbook.cultivation.repository;

import com.farmabook.farmAbook.cultivation.entity.Worker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkerRepository extends JpaRepository<Worker, Long> {
    List<Worker> findByInvestmentId(Long investmentId);

    List<Worker> findByInvestment_InvestmentId(UUID investmentId);

    Optional<Worker> findByWorkerId(UUID workerId);
}
