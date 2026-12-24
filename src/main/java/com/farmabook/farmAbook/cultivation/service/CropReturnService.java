package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.CropReturnCreateRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.CropReturnDTO;
import com.farmabook.farmAbook.cultivation.entity.CropReturn;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.repository.CropReturnRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.land.entity.Parcel;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class CropReturnService {

    private final CropReturnRepository cropReturnRepository;
    private final ParcelCropCycleRepository parcelCropCycleRepository;
    private final FarmerAccessService farmerAccessService;
    private final CropCycleTotalsService cropCycleTotalsService;
    private final CropNameService cropNameService;

    public CropReturnService(CropReturnRepository cropReturnRepository,
                             ParcelCropCycleRepository parcelCropCycleRepository,
                             FarmerAccessService farmerAccessService,
                             CropCycleTotalsService cropCycleTotalsService,
                             CropNameService cropNameService) {
        this.cropReturnRepository = cropReturnRepository;
        this.parcelCropCycleRepository = parcelCropCycleRepository;
        this.farmerAccessService = farmerAccessService;
        this.cropCycleTotalsService = cropCycleTotalsService;
        this.cropNameService = cropNameService;
    }

    @Transactional
    public CropReturnDTO createReturn(UUID userId, CropReturnCreateRequestDTO dto) {
        ParcelCropCycle cycle = getOwnedCycle(userId, dto.getCycleId());
        if (!Boolean.TRUE.equals(cycle.getIsActive())) {
            throw new ResourceNotFoundException("Crop cycle not found");
        }

        CropReturn entry = new CropReturn();
        entry.setCropCycle(cycle);
        entry.setReturnDate(dto.getDate());
        entry.setAmount(dto.getAmount());
        entry.setQuantity(dto.getQuantity() != null ? dto.getQuantity() : BigDecimal.ZERO);
        entry.setDescription(dto.getDescription());
        CropReturn saved = cropReturnRepository.save(entry);

        cropCycleTotalsService.recalculate(cycle);
        return mapToDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<CropReturnDTO> getReturnsByCycle(UUID userId, UUID cycleId) {
        getOwnedCycle(userId, cycleId);
        return cropReturnRepository.findByCropCycle_CycleIdAndIsActiveTrueOrderByReturnDateDesc(cycleId)
                .stream().map(this::mapToDTO).toList();
    }

    @Transactional(readOnly = true)
    public List<CropReturnDTO> getReturnsByFinancialYear(UUID userId, int year) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        FinancialYear fy = new FinancialYear(year);
        return cropReturnRepository.findForFarmer(farmer.getFarmerId(), fy.start(), fy.end())
                .stream().map(this::mapToDTO).toList();
    }

    // Soft delete; deleting twice is fine
    @Transactional
    public void deleteReturn(UUID userId, UUID returnId) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        CropReturn entry = cropReturnRepository.findByReturnId(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        requireOwner(farmer, entry.getCropCycle());
        if (!Boolean.TRUE.equals(entry.getIsActive())) return;

        entry.setIsActive(false);
        cropReturnRepository.save(entry);
        cropCycleTotalsService.recalculate(entry.getCropCycle());
    }

    private ParcelCropCycle getOwnedCycle(UUID userId, UUID cycleId) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        ParcelCropCycle cycle = parcelCropCycleRepository.findByCycleId(cycleId)
                .orElseThrow(() -> new ResourceNotFoundException("Crop cycle not found"));
        requireOwner(farmer, cycle);
        return cycle;
    }

    private void requireOwner(Farmer farmer, ParcelCropCycle cycle) {
        if (!cycle.getParcel().getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to use this crop cycle");
        }
    }

    private CropReturnDTO mapToDTO(CropReturn entry) {
        ParcelCropCycle cycle = entry.getCropCycle();
        Parcel parcel = cycle.getParcel();
        CropReturnDTO dto = new CropReturnDTO();
        dto.setReturnId(entry.getReturnId());
        dto.setDate(entry.getReturnDate());
        dto.setAmount(entry.getAmount());
        dto.setQuantity(entry.getQuantity());
        dto.setDescription(entry.getDescription());
        dto.setCycleId(cycle.getCycleId());
        dto.setCropId(cycle.getCrop().getId());
        dto.setCropName(cycle.getCrop().getCropName());
        dto.setCropDisplayName(cropNameService.displayName(cycle.getCrop(), parcel.getState()));
        dto.setYear(cycle.getYear());
        dto.setSeason(cycle.getSeason());
        return dto;
    }
}
