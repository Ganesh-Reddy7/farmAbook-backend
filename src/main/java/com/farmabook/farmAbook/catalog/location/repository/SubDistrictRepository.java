package com.farmabook.farmAbook.catalog.location.repository;

import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SubDistrictRepository extends JpaRepository<SubDistrict, UUID> {
    List<SubDistrict> findByDistrict_IdOrderByNameEnAsc(UUID districtId);
}
