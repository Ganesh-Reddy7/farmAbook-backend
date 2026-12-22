package com.farmabook.farmAbook.farmer.service;

import com.farmabook.farmAbook.farmer.entity.Farmer;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

@Component
public class FarmerProfileCalculator {

    // One entry per field that counts toward completeness.
    // Add/remove fields here as your required-profile fields change — nothing else needs updating.
    private final List<Function<Farmer, Object>> trackedFields = List.of(
            Farmer::getName,
            Farmer::getPhoneNumber,
            Farmer::getDateOfBirth,
            Farmer::getGender,
            Farmer::getAadhaarNumber,
            Farmer::getFarmSizeAcres,
            Farmer::getVillage,
            Farmer::getSubDistrict,
            Farmer::getDistrict,
            Farmer::getState,
            Farmer::getPincode
    );

    public int calculate(Farmer farmer) {
        long filled = trackedFields.stream()
                .map(getter -> getter.apply(farmer))
                .filter(this::isFilled)
                .count();

        return (int) Math.round((filled * 100.0) / trackedFields.size());
    }

    public void applyCompletionStatus(Farmer farmer) {
        int percentage = calculate(farmer);
        farmer.setProfileSetupPercentage(percentage);
        farmer.setIsProfileComplete(percentage == 100);
    }

    private boolean isFilled(Object value) {
        if (value == null) return false;
        if (value instanceof String s) return !s.isBlank();
        return true;
    }
}
