package com.farmabook.farmAbook.land.repository;

import com.farmabook.farmAbook.land.entity.Parcel;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {
    List<Parcel> findByFarmer_FarmerId(UUID farmerId);
    Optional<Parcel> findByParcelId(UUID parcelId);
    boolean existsByFarmer_FarmerIdAndIsActiveTrue(UUID farmerId);
    long countByFarmer_FarmerIdAndIsActiveTrue(UUID farmerId);
    long countByFarmer_FarmerIdAndIsActiveFalse(UUID farmerId);

}
