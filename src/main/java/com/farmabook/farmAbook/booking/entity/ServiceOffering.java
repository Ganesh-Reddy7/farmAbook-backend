package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.booking.enums.OfferingStatus;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One kind of service of a provider, with prices and the times of the week. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_offerings")
public class ServiceOffering {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id", nullable = false)
    private ServiceProvider provider;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_code", nullable = false)
    private ServiceType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OfferingStatus status = OfferingStatus.PENDING;

    @Column(length = 300)
    private String statusNote;

    @Column(nullable = false, length = 60)
    private String licenceNumber;

    /** So many bookings fit into the same time. For a group it is the number of workers. */
    @Column(nullable = false)
    private Short machines;

    /** False while the provider takes no new bookings. */
    @Column(nullable = false)
    private Boolean isOpen = true;

    @Column(nullable = false)
    private Integer ratingTotal = 0;

    @Column(nullable = false)
    private Integer ratingCount = 0;

    @Column(nullable = false)
    private Integer jobsDone = 0;

    /** By the code of the work. */
    @ElementCollection
    @CollectionTable(name = "service_prices", joinColumns = @JoinColumn(name = "offering_id"))
    @MapKeyColumn(name = "work_code")
    @BatchSize(size = 100)
    private Map<String, WorkPrice> prices = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "service_slots", joinColumns = @JoinColumn(name = "offering_id"))
    @BatchSize(size = 100)
    private Set<WeeklySlot> slots = new HashSet<>();

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public boolean isBookable() {
        return status == OfferingStatus.APPROVED && isOpen;
    }

    /** Average stars with one decimal, or null without ratings. */
    public BigDecimal getRating() {
        return ratingCount == 0 ? null
                : BigDecimal.valueOf(ratingTotal).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
    }
}
