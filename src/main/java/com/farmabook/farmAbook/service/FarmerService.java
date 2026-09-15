package com.farmabook.farmAbook.service;

import com.farmabook.farmAbook.dto.FarmerDTO;
import com.farmabook.farmAbook.dto.FarmerProfileUpdateDTO;
import com.farmabook.farmAbook.dto.FarmerResponseDTO;
import com.farmabook.farmAbook.entity.Farmer;
import com.farmabook.farmAbook.entity.User;
import com.farmabook.farmAbook.enums.OnboardingStatus;
import com.farmabook.farmAbook.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.location.entity.Village;
import com.farmabook.farmAbook.location.repository.VillageRepository;
import com.farmabook.farmAbook.repository.FarmerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        return farmerRepository.save(farmer);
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
