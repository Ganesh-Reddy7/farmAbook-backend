package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageRating;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StorageRatingRepository extends JpaRepository<StorageRating, UUID> {

    List<StorageRating> findTop20ByStorageIdOrderByCreatedAtDesc(UUID storageId);
}
