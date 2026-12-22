package com.farmabook.farmAbook.catalog.crop.repository;

import com.farmabook.farmAbook.catalog.crop.entity.CropCategory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CropCategoryRepository extends JpaRepository<CropCategory, UUID> {
}
