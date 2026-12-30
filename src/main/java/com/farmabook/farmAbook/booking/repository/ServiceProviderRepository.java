package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceProvider;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ServiceProviderRepository extends JpaRepository<ServiceProvider, UUID> {
}
