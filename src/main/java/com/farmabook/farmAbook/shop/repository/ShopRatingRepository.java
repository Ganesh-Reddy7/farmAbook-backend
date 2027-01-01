package com.farmabook.farmAbook.shop.repository;

import com.farmabook.farmAbook.shop.entity.ShopRating;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ShopRatingRepository extends JpaRepository<ShopRating, UUID> {

    List<ShopRating> findTop20ByShopIdOrderByCreatedAtDesc(UUID shopId);
}
