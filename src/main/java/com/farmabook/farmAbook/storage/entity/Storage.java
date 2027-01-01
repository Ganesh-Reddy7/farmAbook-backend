package com.farmabook.farmAbook.storage.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.storage.enums.StorageStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** A cold storage or warehouse. Quantities are in quintals, prices for one quintal and month. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "storages")
public class Storage {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID ownerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_code", nullable = false)
    private StorageType type;

    @Column(nullable = false, length = 150)
    private String name;

    /** Farmers see it, as they go there. */
    @Column(nullable = false, length = 10)
    private String phone;

    @Column(length = 1000)
    private String about;

    /** What can be stored. */
    @Column(nullable = false, length = 300)
    private String goods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode pincode;

    @Column(nullable = false, length = 300)
    private String place;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal capacity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Loading and unloading for one quintal, once. */
    @Column(precision = 10, scale = 2)
    private BigDecimal handling;

    @Column(precision = 10, scale = 2)
    private BigDecimal minQuantity;

    @Column(nullable = false)
    private Short minMonths;

    @Column(precision = 4, scale = 1)
    private BigDecimal temperatureLow;

    @Column(precision = 4, scale = 1)
    private BigDecimal temperatureHigh;

    @Column(nullable = false)
    private Boolean isInsured;

    /** A warehouse receipt that banks lend on. */
    @Column(nullable = false)
    private Boolean givesReceipt;

    @Column(nullable = false)
    private LocalTime opensAt;

    @Column(nullable = false)
    private LocalTime closesAt;

    /** 1 is Monday. */
    private Short closedWeekday;

    @Column(nullable = false, length = 60)
    private String licenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StorageStatus status = StorageStatus.PENDING;

    @Column(length = 300)
    private String statusNote;

    /** False while the owner takes no new bookings. */
    @Column(nullable = false)
    private Boolean isOpen = true;

    @Column(nullable = false)
    private Integer ratingTotal = 0;

    @Column(nullable = false)
    private Integer ratingCount = 0;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public boolean isBookable() {
        return status == StorageStatus.APPROVED && isOpen;
    }

    /** Average stars with one decimal, or null without ratings. */
    public BigDecimal getRating() {
        return ratingCount == 0 ? null
                : BigDecimal.valueOf(ratingTotal).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
    }
}
