package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A user who offers services. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_providers")
public class ServiceProvider {

    @Id
    private UUID userId;

    @Column(nullable = false, length = 150)
    private String name;

    /** For farmers, can differ from the phone of the login. */
    @Column(nullable = false, length = 10)
    private String phone;

    @Column(length = 500)
    private String about;

    /** Where the machines are. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode base;

    @Column(nullable = false)
    private Short radiusKm;

    @ElementCollection
    @CollectionTable(name = "service_days_off", joinColumns = @JoinColumn(name = "provider_id"))
    @Column(name = "day", nullable = false)
    @BatchSize(size = 100)
    private Set<LocalDate> daysOff = new HashSet<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
