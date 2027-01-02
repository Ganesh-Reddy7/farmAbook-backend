package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** What an animal for sale and a wanted one have in common: both are shown for some weeks and can be renewed. */
@Getter
@Setter
@NoArgsConstructor
@MappedSuperclass
public abstract class Listing {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 150)
    private String ownerName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kind_code", nullable = false)
    private LivestockKind kind;

    /** Null when it is not known, or does not matter. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "breed_code")
    private LivestockBreed breed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode pincode;

    @Column(nullable = false)
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ListingStatus status = ListingStatus.ACTIVE;

    /** Why an admin removed it. */
    @Column(length = 300)
    private String statusNote;

    /** The last day it is shown. */
    @Column(nullable = false)
    private LocalDate expiresOn;

    @Column(nullable = false)
    private Boolean isEndTold = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
