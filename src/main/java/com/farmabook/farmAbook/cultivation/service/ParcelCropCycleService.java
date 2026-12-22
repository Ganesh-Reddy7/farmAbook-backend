package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.cultivation.dto.AllocatedCropDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelAreaAvailabilityDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropAllocationDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleBatchRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.ParcelCropCycleResponseDTO;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.land.repository.ParcelRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ParcelCropCycleService {
    @Autowired
    private ParcelCropCycleRepository parcelCropCycleRepository;
    @Autowired
    private CropMetaDataRepository cropMetaDataRepository;
    @Autowired
    FarmerRepository farmerRepository;
    @Autowired
    ParcelRepository parcelRepository;
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ParcelCropCycleService.class);


    // ---- Create or update a crop cycle for a parcel ----
    @Transactional
    public ParcelCropCycleResponseDTO addCropCycle(UUID userId, UUID parcelId, ParcelCropCycleRequestDTO dto) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new RuntimeException("Parcel not found"));

        if (!parcel.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have permission to modify this parcel");
        }

        CropMetaData crop = cropMetaDataRepository.findById(dto.getCropId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid crop id"));

        // Lookup keyed on (parcel, year, season, crop) — same crop in the same slot updates in place;
        // a DIFFERENT crop in the same parcel/year/season creates a new row (intercropping / split-plot support)
        ParcelCropCycle cycle = parcelCropCycleRepository
                .findByParcel_ParcelIdAndYearAndSeasonAndCrop_Id(parcelId, dto.getYear(), dto.getSeason(), dto.getCropId())
                .orElseGet(ParcelCropCycle::new);

        cycle.setParcel(parcel);
        cycle.setCrop(crop);
        cycle.setYear(dto.getYear());
        cycle.setSeason(dto.getSeason());
        cycle.setArea(dto.getArea() != null ? dto.getArea() : parcel.getAreaInAcres());
        cycle.setSowingDate(dto.getSowingDate());
        cycle.setExpectedHarvestDate(dto.getExpectedHarvestDate());
        cycle.setIsActive(true);

        boolean exceeds = checkAreaAllocationExceeded(parcel, dto.getYear(), dto.getSeason(), cycle);

        ParcelCropCycle saved = parcelCropCycleRepository.save(cycle);

        ParcelCropCycleResponseDTO response = mapToCycleDTO(saved);
        response.setAreaExceedsParcelSize(exceeds);
        return response;
    }

    // ---- List all crop cycles for one parcel ----
    @Transactional(readOnly = true)
    public List<ParcelCropCycleResponseDTO> getCropCyclesForParcel(UUID userId, UUID parcelId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new RuntimeException("Parcel not found"));

        if (!parcel.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have permission to view this parcel");
        }

        return parcelCropCycleRepository.findByParcel_ParcelIdOrderByYearDescSeasonDesc(parcelId)
                .stream()
                .filter(ParcelCropCycle::getIsActive)
                .map(this::mapToCycleDTO)
                .collect(Collectors.toList());
    }

    // ---- Soft-delete a crop cycle ----
    @Transactional
    public void deleteCropCycle(UUID userId, UUID cycleId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        ParcelCropCycle cycle = parcelCropCycleRepository.findByCycleId(cycleId)
                .orElseThrow(() -> new RuntimeException("Crop cycle not found"));

        if (!cycle.getParcel().getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have permission to delete this");
        }

        if (!Boolean.TRUE.equals(cycle.getIsActive())) {
            return; // idempotent
        }

        cycle.setIsActive(false);
        parcelCropCycleRepository.save(cycle);
    }

    // ---- Total cultivated area (farmer-level, optionally filtered by year/season) ----
    @Transactional(readOnly = true)
    public BigDecimal getTotalCultivatedArea(UUID userId, Integer year, Season season) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        List<ParcelCropCycle> cycles = (year != null && season != null)
                ? parcelCropCycleRepository.findByParcel_Farmer_FarmerIdAndYearAndSeasonAndIsActiveTrue(farmer.getFarmerId(), year, season)
                : parcelCropCycleRepository.findByParcel_Farmer_FarmerIdAndIsActiveTrue(farmer.getFarmerId());

        return cycles.stream()
                .map(ParcelCropCycle::getArea)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ---- Soft validation: does the parcel's total allocated crop area exceed its physical size? ----
// Does NOT throw — intercropping is a legitimate case; the caller surfaces this as a UI warning instead.
    private boolean checkAreaAllocationExceeded(Parcel parcel, Integer year, Season season, ParcelCropCycle currentCycle) {
        if (parcel.getAreaInAcres() == null) return false;

        List<ParcelCropCycle> existingCycles = getOverlappingCycles(parcel.getParcelId(), year, season);

        BigDecimal allocated = existingCycles.stream()
                .filter(c -> currentCycle.getId() == null || !c.getId().equals(currentCycle.getId()))
                .map(ParcelCropCycle::getArea)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(currentCycle.getArea() != null ? currentCycle.getArea() : BigDecimal.ZERO);

        boolean exceeds = allocated.compareTo(parcel.getAreaInAcres()) > 0;
        if (exceeds) {
            log.warn("Parcel {} has {} acres allocated (incl. cross-season overlap) in {} {}, exceeding parcel size {} acres",
                    parcel.getParcelId(), allocated, season, year, parcel.getAreaInAcres());
        }
        return exceeds;
    }

    @Transactional(readOnly = true)
    public List<ParcelCropCycleResponseDTO> getCropCyclesByYear(UUID userId, Integer year, Season season) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        List<ParcelCropCycle> cycles = (season != null)
                ? parcelCropCycleRepository.findByParcel_Farmer_FarmerIdAndYearAndSeasonAndIsActiveTrue(
                farmer.getFarmerId(), year, season)
                : parcelCropCycleRepository.findByParcel_Farmer_FarmerIdAndYearAndIsActiveTrue(
                farmer.getFarmerId(), year);

        return cycles.stream()
                .map(this::mapToCycleDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ParcelAreaAvailabilityDTO getAvailableArea(UUID userId, UUID parcelId, Integer year, Season season) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new RuntimeException("Parcel not found"));

        if (!parcel.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have permission to view this parcel");
        }

        BigDecimal totalArea = parcel.getAreaInAcres();
        if (totalArea == null) {
            totalArea = BigDecimal.ZERO;
        }

        List<ParcelCropCycle> relevantCycles = getOverlappingCycles(parcelId, year, season);

        List<AllocatedCropDTO> allocations = relevantCycles.stream()
                .map(c -> new AllocatedCropDTO(
                        c.getCrop().getId(),
                        c.getCrop().getCropName(),
                        c.getArea() != null ? c.getArea() : BigDecimal.ZERO))
                .collect(Collectors.toList());

        BigDecimal allocated = allocations.stream()
                .map(AllocatedCropDTO::getArea)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal available = totalArea.subtract(allocated);

        return new ParcelAreaAvailabilityDTO(totalArea, allocated, available, allocations);
    }

    @Transactional
    public List<ParcelCropCycleResponseDTO> setCropCyclesForSeason(
            UUID userId, UUID parcelId, ParcelCropCycleBatchRequestDTO dto) {

        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new RuntimeException("Parcel not found"));

        if (!parcel.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not have permission to modify this parcel");
        }

        // Reject duplicate crops within the same submission
        long distinctCrops = dto.getCrops().stream().map(ParcelCropAllocationDTO::getCropId).distinct().count();
        if (distinctCrops != dto.getCrops().size()) {
            throw new IllegalArgumentException("Duplicate crop entries in the same submission");
        }

        BigDecimal totalRequested = dto.getCrops().stream()
                .map(ParcelCropAllocationDTO::getArea)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Existing cycles that overlap this (year, season) slot — includes YEARLY rows when relevant,
        // EXCLUDING this exact (parcel, year, season) batch itself, since we're about to replace it
        List<ParcelCropCycle> overlapping = getOverlappingCycles(parcelId, dto.getYear(), dto.getSeason());
        List<ParcelCropCycle> otherOccupants = overlapping.stream()
                .filter(c -> c.getSeason() != dto.getSeason()) // exclude the slot being replaced — it's being overwritten
                .collect(Collectors.toList());

        BigDecimal alreadyOccupiedByOthers = otherOccupants.stream()
                .map(ParcelCropCycle::getArea)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal parcelArea = parcel.getAreaInAcres();
        BigDecimal totalWithOverlap = totalRequested.add(alreadyOccupiedByOthers);

        if (parcelArea != null && totalWithOverlap.compareTo(parcelArea) > 0 && !dto.isAllowOverAllocation()) {
            throw new IllegalArgumentException(
                    String.format("Total crop area (%.2f acres requested + %.2f acres already committed by other seasons/yearly crops = %.2f) " +
                                    "exceeds parcel size (%.2f acres). Set allowOverAllocation=true if intentional.",
                            totalRequested, alreadyOccupiedByOthers, totalWithOverlap, parcelArea));
        }

        // Replace semantics: deactivate existing cycles for THIS exact (parcel, year, season) not present in the new list
        List<ParcelCropCycle> existingForThisSlot = parcelCropCycleRepository
                .findByParcel_ParcelIdAndYearAndSeasonAndIsActiveTrue(parcelId, dto.getYear(), dto.getSeason());

        List<UUID> submittedCropIds = dto.getCrops().stream()
                .map(ParcelCropAllocationDTO::getCropId)
                .collect(Collectors.toList());

        for (ParcelCropCycle old : existingForThisSlot) {
            if (!submittedCropIds.contains(old.getCrop().getId())) {
                old.setIsActive(false);
                parcelCropCycleRepository.save(old);
            }
        }

        // Upsert each submitted crop
        List<ParcelCropCycle> saved = new ArrayList<>();
        for (ParcelCropAllocationDTO allocation : dto.getCrops()) {
            CropMetaData crop = cropMetaDataRepository.findById(allocation.getCropId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid crop id: " + allocation.getCropId()));

            ParcelCropCycle cycle = parcelCropCycleRepository
                    .findByParcel_ParcelIdAndYearAndSeasonAndCrop_Id(parcelId, dto.getYear(), dto.getSeason(), allocation.getCropId())
                    .orElseGet(ParcelCropCycle::new);

            cycle.setParcel(parcel);
            cycle.setCrop(crop);
            cycle.setYear(dto.getYear());
            cycle.setSeason(dto.getSeason());
            cycle.setArea(allocation.getArea());
            cycle.setSowingDate(allocation.getSowingDate());
            cycle.setExpectedHarvestDate(allocation.getExpectedHarvestDate());
            cycle.setIsActive(true);

            saved.add(parcelCropCycleRepository.save(cycle));
        }

        return saved.stream().map(this::mapToCycleDTO).collect(Collectors.toList());
    }

    private List<ParcelCropCycle> getOverlappingCycles(UUID parcelId, Integer year, Season season) {
        if (season == Season.YEARLY) {
            return parcelCropCycleRepository.findByParcel_ParcelIdAndYearAndIsActiveTrue(parcelId, year);
        }

        List<ParcelCropCycle> seasonal = parcelCropCycleRepository
                .findByParcel_ParcelIdAndYearAndSeasonAndIsActiveTrue(parcelId, year, season);

        List<ParcelCropCycle> yearly = parcelCropCycleRepository
                .findByParcel_ParcelIdAndYearAndSeasonAndIsActiveTrue(parcelId, year, Season.YEARLY);

        List<ParcelCropCycle> combined = new ArrayList<>(seasonal);
        combined.addAll(yearly);
        return combined;
    }

    private BigDecimal toBigDecimal(Double value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }

    private ParcelCropCycleResponseDTO mapToCycleDTO(ParcelCropCycle cycle) {
        ParcelCropCycleResponseDTO dto = new ParcelCropCycleResponseDTO();
        dto.setCycleId(cycle.getCycleId());
        dto.setParcelId(cycle.getParcel().getParcelId());
        dto.setYear(cycle.getYear());
        dto.setSeason(cycle.getSeason());

        dto.setCropId(cycle.getCrop().getId());
        dto.setCropName(cycle.getCrop().getCropName());

        String stateCode = cycle.getParcel().getState() != null
                ? cycle.getParcel().getState().getStateCode() : null;
        dto.setCropDisplayName(stateCode != null
                ? cycle.getCrop().getVernacularName(stateCode)
                : cycle.getCrop().getCropName());

        dto.setArea(cycle.getArea());
        dto.setSowingDate(cycle.getSowingDate());
        dto.setExpectedHarvestDate(cycle.getExpectedHarvestDate());
        dto.setActualHarvestDate(cycle.getActualHarvestDate());

        dto.setTotalInvestment(cycle.getTotalInvestment());
        dto.setRemainingInvestment(cycle.getRemainingInvestment());
        dto.setTotalReturns(cycle.getTotalReturns());
        dto.setTotalProduction(cycle.getTotalProduction());

        dto.setIsActive(cycle.getIsActive());
        return dto;
    }
}
