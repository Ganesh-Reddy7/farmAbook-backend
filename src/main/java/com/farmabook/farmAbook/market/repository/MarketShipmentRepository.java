package com.farmabook.farmAbook.market.repository;

import com.farmabook.farmAbook.market.entity.MarketShipment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MarketShipmentRepository extends JpaRepository<MarketShipment, UUID> {
}
