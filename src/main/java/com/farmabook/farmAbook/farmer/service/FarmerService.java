package com.farmabook.farmAbook.farmer.service;

import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.catalog.location.repository.VillageRepository;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.dto.FarmerDTO;
import com.farmabook.farmAbook.farmer.dto.FarmerProfileUpdateDTO;
import com.farmabook.farmAbook.farmer.dto.FarmerResponseDTO;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.enums.OnboardingStatus;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.land.repository.ParcelRepository;

import com.farmabook.farmAbook.farmer.event.FarmerCreatedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FarmerService {
    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmerProfileCalculator profileCalculator;

    @Autowired
    private VillageRepository villageRepository;

    @Autowired
    private ParcelRepository parcelRepository;
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    public FarmerDTO createFarmer(FarmerDTO dto) {
        Farmer farmer = new Farmer();
        farmer.setName(dto.getName());
        farmer.setLocation(dto.getLocation());
        farmer.setPhoneNumber(dto.getPhoneNumber());
        Farmer saved = farmerRepository.save(farmer);
        dto.setId(saved.getId());
        return dto;
    }

    // Called at signup / become-farmer — creates the initial Farmer row
    @Transactional
    public Farmer createInitialFarmerProfile(User user) {
        Farmer farmer = new Farmer();
        farmer.setUser(user);
        farmer.setName(user.getUsername());
        farmer.setPhoneNumber(user.getPhone());
        farmer.setUser(user);
        profileCalculator.applyCompletionStatus(farmer); // sets percentage + isProfileComplete
        Farmer saved = farmerRepository.save(farmer);
        eventPublisher.publishEvent(new FarmerCreatedEvent(saved));
        return saved;
    }

    // Called when the user fills in personal details after signup
    @Transactional
    public FarmerResponseDTO completePersonalDetails(UUID userId, FarmerProfileUpdateDTO dto) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));

        farmer.setName(dto.getName());
        farmer.setDateOfBirth(dto.getDateOfBirth());
        farmer.setGender(dto.getGender());
        farmer.setAadhaarNumber(dto.getAadhaarNumber());
        farmer.setFarmSizeAcres(dto.getFarmSizeInAcres());
        farmer.setPincode(dto.getPincode());

        if (dto.getVillageId() != null) {
            Village village = villageRepository.findById(dto.getVillageId())
                    .orElseThrow(() -> new RuntimeException("Invalid village id"));
            applyLocationHierarchy(farmer, village); // derives subDistrict/district/state from village
        }

        profileCalculator.applyCompletionStatus(farmer); // sets profileSetupPercentage + isProfileComplete

        Farmer saved = farmerRepository.save(farmer);
        return mapToDTO(saved);
    }

    private void applyLocationHierarchy(Farmer farmer, Village village) {
        farmer.setVillage(village);
        farmer.setSubDistrict(village.getSubDistrict());
        farmer.setDistrict(village.getSubDistrict().getDistrict());
        farmer.setState(village.getSubDistrict().getDistrict().getState());
    }

    // Recalculates Farmer.farmSizeAcres as the sum of all active parcels' areaInAcres
    public void recalculateFarmSize(Farmer farmer) {
        List<Parcel> activeParcels = parcelRepository.findByFarmer_FarmerId(farmer.getFarmerId())
                .stream()
                .filter(Parcel::getIsActive)
                .collect(Collectors.toList());

        BigDecimal totalAcres = activeParcels.stream()
                .map(Parcel::getAreaInAcres)
                .filter(java.util.Objects::nonNull) // skip parcels where conversion couldn't be computed
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        farmer.setFarmSizeAcres(totalAcres.doubleValue());

        profileCalculator.applyCompletionStatus(farmer); // farm size affects completeness too
        farmerRepository.save(farmer);
    }

    private FarmerResponseDTO mapToDTO(Farmer farmer) {
        FarmerResponseDTO dto = new FarmerResponseDTO();
        dto.setFarmerId(farmer.getFarmerId());
        dto.setName(farmer.getName());
        dto.setProfileSetupPercentage(farmer.getProfileSetupPercentage());
        dto.setIsProfileComplete(farmer.getIsProfileComplete());
        return dto;
    }

    public List<FarmerDTO> getAllFarmers() {
        return farmerRepository.findAll()
                .stream()
                .map(f -> {
                    FarmerDTO dto = new FarmerDTO();
                    dto.setId(f.getId());
                    dto.setName(f.getName());
                    dto.setLocation(f.getLocation());
                    dto.setPhoneNumber(f.getPhoneNumber());
                    return dto;
                }).collect(Collectors.toList());
    }

    public FarmerDTO getFarmerById(Long id) {
        Farmer farmer = farmerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found with id " + id));
        FarmerDTO dto = new FarmerDTO();
        dto.setId(farmer.getId());
        dto.setName(farmer.getName());
        dto.setLocation(farmer.getLocation());
        dto.setPhoneNumber(farmer.getPhoneNumber());
        return dto;
    }

    public void deleteFarmer(Long id) {
        Farmer farmer = farmerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found with id " + id));
        farmerRepository.delete(farmer);
    }
}
