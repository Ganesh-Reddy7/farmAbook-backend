package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StorageTypeRepository extends JpaRepository<StorageType, String> {

    List<StorageType> findByIsActiveTrueOrderByPosition();
}
