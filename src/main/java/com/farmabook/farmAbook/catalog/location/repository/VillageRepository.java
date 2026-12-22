package com.farmabook.farmAbook.catalog.location.repository;

import com.farmabook.farmAbook.catalog.location.entity.Village;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface VillageRepository extends JpaRepository<Village, UUID> {
    List<Village> findBySubDistrict_IdOrderByNameEnAsc(UUID subDistrictId);

    // Villages can run into the tens of thousands per sub-district in dense areas —
    // worth a search-as-you-type option using the existing GIN index on name_en
    @Query(value = "SELECT * FROM villages WHERE sub_district_id = :subDistrictId " +
            "AND to_tsvector('simple', name_en) @@ plainto_tsquery('simple', :search) " +
            "ORDER BY name_en", nativeQuery = true)
    List<Village> searchInSubDistrict(@Param("subDistrictId") UUID subDistrictId, @Param("search") String search);
}
