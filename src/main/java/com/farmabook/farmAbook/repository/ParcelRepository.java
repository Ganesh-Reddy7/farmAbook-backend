package com.farmabook.farmAbook.repository;

import com.farmabook.farmAbook.entity.Parcel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {
    List<Parcel> findByFarmer_FarmerId(UUID farmerId);
}
