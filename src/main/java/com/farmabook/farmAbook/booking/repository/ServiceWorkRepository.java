package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceWork;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceWorkRepository extends JpaRepository<ServiceWork, String> {

    List<ServiceWork> findByIsActiveTrueOrderByPosition();
}
