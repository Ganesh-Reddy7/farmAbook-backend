package com.farmabook.farmAbook.catalog.location.repository;

import com.farmabook.farmAbook.catalog.location.entity.District;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DistrictRepository extends JpaRepository<District, UUID> {
    List<District> findByState_IdOrderByNameEnAsc(UUID stateId);
}
