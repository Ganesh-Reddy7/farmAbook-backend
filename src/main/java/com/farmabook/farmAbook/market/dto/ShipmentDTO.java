package com.farmabook.farmAbook.market.dto;

import com.farmabook.farmAbook.market.entity.MarketShipment;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ShipmentDTO(
        LocalDate pickupDate,
        String vehicleNumber,
        String driverName,
        String driverPhone,
        LocalDateTime departedAt,
        LocalDateTime deliveredAt) {

    public static ShipmentDTO of(MarketShipment shipment) {
        return new ShipmentDTO(shipment.getPickupDate(), shipment.getVehicleNumber(), shipment.getDriverName(),
                shipment.getDriverPhone(), shipment.getDepartedAt(), shipment.getDeliveredAt());
    }
}
