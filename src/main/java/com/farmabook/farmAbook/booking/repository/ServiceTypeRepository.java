package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceTypeRepository extends JpaRepository<ServiceType, String> {

    List<ServiceType> findByIsActiveTrueOrderByPosition();
}
