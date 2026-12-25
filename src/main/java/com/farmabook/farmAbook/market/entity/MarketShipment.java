package com.farmabook.farmAbook.market.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** One transport collects the whole order. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_shipments")
public class MarketShipment {

    @Id
    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "pickup_date", nullable = false)
    private LocalDate pickupDate;

    @Column(name = "vehicle_number", nullable = false, length = 20)
    private String vehicleNumber;

    @Column(name = "driver_name", nullable = false, length = 100)
    private String driverName;

    @Column(name = "driver_phone", nullable = false, length = 15)
    private String driverPhone;

    @Column(name = "departed_at")
    private LocalDateTime departedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
}
