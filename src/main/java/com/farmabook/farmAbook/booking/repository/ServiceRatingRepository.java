package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceRating;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceRatingRepository extends JpaRepository<ServiceRating, UUID> {

    List<ServiceRating> findTop20ByOfferingIdOrderByCreatedAtDesc(UUID offeringId);
}
