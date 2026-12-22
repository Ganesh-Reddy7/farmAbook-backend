package com.farmabook.farmAbook.cropMetaData.repository;

import com.farmabook.farmAbook.cropMetaData.entity.CropCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CropCategoryRepository extends JpaRepository<CropCategory, UUID> {
}
