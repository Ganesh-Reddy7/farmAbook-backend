package com.farmabook.farmAbook.farmer.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Ownership checks for legacy endpoints that still receive a Long farmerId from the client.
 * The farmer is always resolved from the JWT user; the client's id is only compared against it.
 */
@Service
public class FarmerAccessService {

    private final FarmerRepository farmerRepository;

    public FarmerAccessService(FarmerRepository farmerRepository) {
        this.farmerRepository = farmerRepository;
    }

    // Returns the logged-in user's farmer, or throws if farmerId is someone else's (or missing)
    public Farmer requireOwnFarmer(UUID userId, Long farmerId) {
        Farmer farmer = farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer profile not found for user " + userId));
        if (!farmer.getId().equals(farmerId)) {
            throw new AccessDeniedException("You do not have permission to access this farmer's data");
        }
        return farmer;
    }
}
