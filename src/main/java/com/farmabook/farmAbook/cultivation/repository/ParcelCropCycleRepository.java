package com.farmabook.farmAbook.cultivation.repository;

import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParcelCropCycleRepository extends JpaRepository<ParcelCropCycle, Long> {

    Optional<ParcelCropCycle> findByCycleId(UUID cycleId);

    List<ParcelCropCycle> findByParcel_ParcelIdOrderByYearDescSeasonDesc(UUID parcelId);

    Optional<ParcelCropCycle> findByParcel_ParcelIdAndYearAndSeasonAndCrop_Id(
            UUID parcelId, Integer year, Season season, UUID cropId);

    List<ParcelCropCycle> findByParcel_ParcelIdAndYearAndSeasonAndIsActiveTrue(
            UUID parcelId, Integer year, Season season);

    List<ParcelCropCycle> findByParcel_Farmer_FarmerIdAndIsActiveTrue(UUID farmerId);

    List<ParcelCropCycle> findByParcel_Farmer_FarmerIdAndYearAndSeasonAndIsActiveTrue(
            UUID farmerId, Integer year, Season season);
    // New — year required, season optional
    List<ParcelCropCycle> findByParcel_Farmer_FarmerIdAndYearAndIsActiveTrue(
            UUID farmerId, Integer year);

    List<ParcelCropCycle> findByParcel_ParcelIdAndYearAndIsActiveTrue(UUID parcelId, Integer year);
}
