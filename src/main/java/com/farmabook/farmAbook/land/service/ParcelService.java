package com.farmabook.farmAbook.land.service;

import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.catalog.location.repository.VillageRepository;
import com.farmabook.farmAbook.common.exception.ProfileIncompleteException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.land.dto.ParcelCreateRequestDTO;
import com.farmabook.farmAbook.land.dto.ParcelResponseDTO;
import com.farmabook.farmAbook.land.dto.ParcelStatusResponseDTO;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.land.repository.ParcelRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ParcelService {
    @Autowired private ParcelRepository parcelRepository;
    @Autowired private VillageRepository villageRepository;
    @Autowired private AreaConversionService areaConversionService;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private FarmerService farmerService;

    @Transactional
    public ParcelResponseDTO createParcel(UUID userId, ParcelCreateRequestDTO dto) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        if (!Boolean.TRUE.equals(farmer.getIsProfileComplete())) {
            throw new ProfileIncompleteException("Complete your farmer profile before adding a parcel");
        }

        Village village = villageRepository.findById(dto.getVillageId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid village id"));

        Parcel parcel = new Parcel();
        parcel.setFarmer(farmer);
        parcel.setVillage(village);
        parcel.setSubDistrict(village.getSubDistrict());
        parcel.setDistrict(village.getSubDistrict().getDistrict());
        parcel.setState(village.getSubDistrict().getDistrict().getState());

        parcel.setPincode(dto.getPincode());
        parcel.setSurveyNumber(dto.getSurveyNumber());
        parcel.setSurveyNumberType(dto.getSurveyNumberType());
        parcel.setKhataNumber(dto.getKhataNumber());

        parcel.setArea(dto.getArea());
        parcel.setAreaUnit(dto.getAreaUnit());

        var conversion = areaConversionService.toAcres(
                dto.getArea(), dto.getAreaUnit(), parcel.getState().getStateCode());
        parcel.setAreaInAcres(conversion.areaInAcres); // may be null if unit/state combo isn't in our table yet

        parcel.setLatitude(dto.getLatitude());
        parcel.setLongitude(dto.getLongitude());
        parcel.setOwnershipType(dto.getOwnershipType());
        parcel.setOwnerNameAsPerRecord(dto.getOwnerNameAsPerRecord());
        parcel.setDocumentType(dto.getDocumentType());
        parcel.setDocumentNumber(dto.getDocumentNumber());
        parcel.setDocumentUrl(dto.getDocumentUrl());
        parcel.setSoilType(dto.getSoilType());
        parcel.setIrrigationType(dto.getIrrigationType());
        parcel.setCurrentCropType(dto.getCurrentCropType());

        Parcel saved = parcelRepository.save(parcel);
        farmerService.recalculateFarmSize(farmer);
        return mapToParcelDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<ParcelResponseDTO> getMyParcels(UUID userId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        return parcelRepository.findByFarmer_FarmerId(farmer.getFarmerId())
                .stream()
                .filter(Parcel::getIsActive) // hide soft-deleted parcels
                .map(this::mapToParcelDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteParcel(UUID userId, UUID parcelId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new RuntimeException("Parcel not found"));

        // Ownership check — a farmer can only delete their own parcel
        if (!parcel.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to delete this parcel");
        }

        if (!Boolean.TRUE.equals(parcel.getIsActive())) {
            return; // already deleted — idempotent, no-op
        }
        parcel.setIsActive(false);
        parcelRepository.save(parcel);
        farmerService.recalculateFarmSize(farmer); // removed parcel's area must drop out of the total
    }

    /** Units a parcel in this state can be entered in, because their size in acres is known. */
    public List<AreaUnit> getAreaUnits(String stateCode) {
        return areaConversionService.supportedUnits(stateCode);
    }

    @Transactional(readOnly = true)
    public ParcelStatusResponseDTO getParcelStatus(UUID userId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        long activeCount = parcelRepository.countByFarmer_FarmerIdAndIsActiveTrue(farmer.getFarmerId());
        long inactiveCount = parcelRepository.countByFarmer_FarmerIdAndIsActiveFalse(farmer.getFarmerId());

        return new ParcelStatusResponseDTO(
                activeCount > 0,
                activeCount,
                inactiveCount,
                activeCount + inactiveCount
        );
    }

    private ParcelResponseDTO mapToParcelDTO(Parcel parcel) {
        ParcelResponseDTO dto = new ParcelResponseDTO();
        dto.setParcelId(parcel.getParcelId());

        dto.setStateName(parcel.getState() != null ? parcel.getState().getNameEn() : null);
        dto.setDistrictName(parcel.getDistrict() != null ? parcel.getDistrict().getNameEn() : null);
        dto.setSubDistrictName(parcel.getSubDistrict() != null ? parcel.getSubDistrict().getNameEn() : null);
        dto.setVillageName(parcel.getVillage() != null ? parcel.getVillage().getNameEn() : null);
        dto.setPincode(parcel.getPincode());

        dto.setSurveyNumber(parcel.getSurveyNumber());
        dto.setSurveyNumberType(parcel.getSurveyNumberType());
        dto.setKhataNumber(parcel.getKhataNumber());

        dto.setArea(parcel.getArea());
        dto.setAreaUnit(parcel.getAreaUnit());
        dto.setAreaInAcres(parcel.getAreaInAcres());

        dto.setLatitude(parcel.getLatitude());
        dto.setLongitude(parcel.getLongitude());

        dto.setOwnershipType(parcel.getOwnershipType());
        dto.setOwnerNameAsPerRecord(parcel.getOwnerNameAsPerRecord());
        dto.setDocumentType(parcel.getDocumentType());
        dto.setDocumentNumber(parcel.getDocumentNumber());
        dto.setDocumentUrl(parcel.getDocumentUrl());

        dto.setSoilType(parcel.getSoilType());
        dto.setIrrigationType(parcel.getIrrigationType());
        dto.setCurrentCropType(parcel.getCurrentCropType());

        dto.setIsActive(parcel.getIsActive());
        dto.setCreatedAt(parcel.getCreatedAt());

        return dto;
    }

//    private ParcelResponseDTO mapToParcelDTO(Parcel parcel) {
//        ParcelResponseDTO dto = new ParcelResponseDTO();
//        dto.setParcelId(parcel.getParcelId());
//        dto.setVillageName(parcel.getVillage().getNameEn());
//        dto.setSurveyNumber(parcel.getSurveyNumber());
//        dto.setArea(parcel.getArea());
//        dto.setAreaUnit(parcel.getAreaUnit());
//        dto.setAreaInAcres(parcel.getAreaInAcres());
//        dto.setOwnershipType(parcel.getOwnershipType());
//        return dto;
//    }
}
