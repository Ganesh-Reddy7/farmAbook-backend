package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopCategory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopCategoryRepository extends JpaRepository<ShopCategory, String> {

    List<ShopCategory> findByIsActiveTrueOrderByPosition();
}
