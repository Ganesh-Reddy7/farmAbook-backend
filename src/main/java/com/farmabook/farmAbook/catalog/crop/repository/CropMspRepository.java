package com.farmabook.farmAbook.catalog.crop.repository;

import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface CropMspRepository extends JpaRepository<CropMsp, UUID> {

    /** The price in force on a day. */
    Optional<CropMsp> findFirstByCrop_IdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(UUID cropId, LocalDate day);
}
