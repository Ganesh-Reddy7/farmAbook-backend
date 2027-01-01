package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** One shop per user. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shops")
public class Shop {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 150)
    private String name;

    /** Farmers see it. */
    @Column(nullable = false, length = 10)
    private String phone;

    @Column(length = 1000)
    private String about;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode pincode;

    @Column(nullable = false, length = 300)
    private String place;

    @Column(nullable = false)
    private LocalTime opensAt;

    @Column(nullable = false)
    private LocalTime closesAt;

    /** 1 is Monday. */
    private Short closedWeekday;

    /** Null when farmers must come. */
    private Short deliveryKm;

    /** Null when it is free. */
    @Column(precision = 10, scale = 2)
    private BigDecimal deliveryCharge;

    /** Delivery is free from this total. */
    @Column(precision = 12, scale = 2)
    private BigDecimal freeFrom;

    /** False while it takes no new orders. */
    @Column(nullable = false)
    private Boolean isOpen = true;

    @Column(nullable = false)
    private Integer ratingTotal = 0;

    @Column(nullable = false)
    private Integer ratingCount = 0;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** Average stars with one decimal, or null without ratings. */
    public BigDecimal getRating() {
        return ratingCount == 0 ? null
                : BigDecimal.valueOf(ratingTotal).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
    }

    /** What bringing goods of this value costs. */
    public BigDecimal deliveryFor(BigDecimal goods) {
        boolean free = deliveryCharge == null || freeFrom != null && goods.compareTo(freeFrom) >= 0;
        return free ? BigDecimal.ZERO : deliveryCharge;
    }
}
