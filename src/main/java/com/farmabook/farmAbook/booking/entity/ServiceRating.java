package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_ratings")
public class ServiceRating {

    @Id
    private UUID bookingId;

    @Column(nullable = false)
    private UUID offeringId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false)
    private Short stars;

    @Column(length = 500)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
