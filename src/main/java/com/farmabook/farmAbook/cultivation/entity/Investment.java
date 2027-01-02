package com.farmabook.farmAbook.cultivation.entity;

import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.legacy.entity.Crop;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "investment")
public class Investment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @UuidGenerator
    @Column(name = "investment_id", updatable = false, unique = true)
    private UUID investmentId;

    private String description;
    private LocalDate date;

    @Column(name = "amount")
    private Double amount; // keep as Double for now — don't fight two migrations at once

    private Double remainingAmount;

    @ManyToOne
    @JoinColumn(name = "farmer_id")
    private Farmer farmer;

    // OLD — keep temporarily so existing services still compile
    @ManyToOne
    @JoinColumn(name = "crop_id")
    private Crop crop;

    // NEW — add alongside, nullable for now
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cycle_id", referencedColumnName = "cycle_id")
    private ParcelCropCycle cropCycle;

    /** The booked service it is the cost of, if any. */
    @Column(name = "booking_id")
    private UUID bookingId;

    /** The finished rent in Rent & Buy it is the cost of, if any. */
    @Column(name = "deal_id")
    private UUID dealId;

    /** The finished storage booking it is the cost of, or null. */
    @Column(name = "storage_booking_id")
    private UUID storageBookingId;

    /** The finished order of a shop it is the cost of, or null. */
    @Column(name = "shop_order_id")
    private UUID shopOrderId;

    /** The request with which an animal was bought that it is the cost of, or null. */
    @Column(name = "livestock_request_id")
    private UUID livestockRequestId;

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Worker> workers = new ArrayList<>();

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReturnEntry> returnEntries = new ArrayList<>();

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ... getters/setters for everything, old style is fine to keep if @Data isn't safe to add yet
}