package com.farmabook.farmAbook.mandi.repository;

import com.farmabook.farmAbook.mandi.entity.MandiMarket;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MandiMarketRepository extends JpaRepository<MandiMarket, UUID> {
}
