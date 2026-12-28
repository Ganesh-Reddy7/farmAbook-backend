package com.farmabook.farmAbook.tractor.repository;

import com.farmabook.farmAbook.tractor.entity.TractorFuelCheck;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TractorFuelCheckRepository extends JpaRepository<TractorFuelCheck, UUID> {

    List<TractorFuelCheck> findByTractor_IdOrderByCreatedAtDesc(Long tractorId);
}
