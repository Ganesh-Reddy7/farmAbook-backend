package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopLicenceType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopLicenceTypeRepository extends JpaRepository<ShopLicenceType, String> {

    List<ShopLicenceType> findAllByOrderByPosition();
}
