package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopLicenceDocument;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ShopLicenceDocumentRepository extends JpaRepository<ShopLicenceDocument, UUID> {
}
