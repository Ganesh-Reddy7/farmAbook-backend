package com.farmabook.farmAbook.farmer.repository;

import com.farmabook.farmAbook.farmer.entity.Farmer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FarmerRepository extends JpaRepository<Farmer, Long> {
    Optional<Farmer> findByUser_UserId(UUID userId);
    boolean existsByAadhaarNumberAndIdNot(String aadhaarNumber, Long id);

    // You can add custom queries later if needed
}
