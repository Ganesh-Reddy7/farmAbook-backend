package com.farmabook.farmAbook.service;

import com.farmabook.farmAbook.entity.User;
import com.farmabook.farmAbook.profilecompletion.service.ProfileCompletionChecker;
import com.farmabook.farmAbook.repository.FarmerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class FarmerProfileCompletionChecker implements ProfileCompletionChecker {

    @Autowired
    private FarmerRepository farmerRepository;

    @Override
    public String getRoleType() {
        return "FARMER";
    }

    @Override
    public boolean isComplete(User user) {
        return farmerRepository.findByUser_UserId(user.getUserId())
                .map(farmer -> Boolean.TRUE.equals(farmer.getIsProfileComplete()))
                .orElse(false); // no Farmer row at all → definitely incomplete
    }

    @Override
    public String getIncompleteAction() {
        return "COMPLETE_FARMER_PROFILE";
    }
}
