package com.farmabook.farmAbook.farmer.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Resolves the farmer from the JWT user. Legacy endpoints that still receive a Long farmerId from the
 * client use requireOwnFarmer, which only compares that id against the logged-in farmer.
 */
@Service
public class FarmerAccessService {

    private final FarmerRepository farmerRepository;

    public FarmerAccessService(FarmerRepository farmerRepository) {
        this.farmerRepository = farmerRepository;
    }

    public Farmer requireFarmer(UUID userId) {
        return farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer profile not found for user " + userId));
    }

    // Returns the logged-in user's farmer, or throws if farmerId is someone else's (or missing)
    public Farmer requireOwnFarmer(UUID userId, Long farmerId) {
        Farmer farmer = requireFarmer(userId);
        if (!farmer.getId().equals(farmerId)) {
            throw new AccessDeniedException("You do not have permission to access this farmer's data");
        }
        return farmer;
    }
}
