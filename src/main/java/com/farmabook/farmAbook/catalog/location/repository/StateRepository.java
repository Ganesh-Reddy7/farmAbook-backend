package com.farmabook.farmAbook.catalog.location.repository;

import com.farmabook.farmAbook.catalog.location.entity.State;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StateRepository extends JpaRepository<State, UUID> {
    // findAll() is enough — dropdown needs the full list
}
