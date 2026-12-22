package com.farmabook.farmAbook.catalog.crop.repository;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CropMetaDataRepository extends JpaRepository<CropMetaData, UUID> {

    List<CropMetaData> findByCategory_IdOrderByCropNameAsc(UUID categoryId);

    @Query(value = "SELECT * FROM crops WHERE lower(crop_name) LIKE lower(concat('%', :search, '%')) " +
            "ORDER BY crop_name", nativeQuery = true)
    List<CropMetaData> searchByName(@Param("search") String search);
}
