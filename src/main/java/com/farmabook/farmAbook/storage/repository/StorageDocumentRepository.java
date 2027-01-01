package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageDocument;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StorageDocumentRepository extends JpaRepository<StorageDocument, UUID> {
}
