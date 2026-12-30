package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceDocument;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ServiceDocumentRepository extends JpaRepository<ServiceDocument, UUID> {
}
