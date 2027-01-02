package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockBreed;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LivestockBreedRepository extends JpaRepository<LivestockBreed, String> {

    List<LivestockBreed> findByIsActiveTrueOrderByPosition();
}
