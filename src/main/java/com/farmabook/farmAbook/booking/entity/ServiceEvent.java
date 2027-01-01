package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.booking.enums.ServiceEventType;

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
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/** A step of a booking, and the notice about it for the other side. The app writes the sentence. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_events")
public class ServiceEvent {

    @Id
    @UuidGenerator
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ServiceEventType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private ServiceBooking booking;

    /** Only for the decisions of an admin. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offering_id")
    private ServiceOffering offering;

    @Column(nullable = false)
    private UUID recipientId;

    /** Who did it. */
    @Column(length = 150)
    private String person;

    /** Which weather, null for everything else. */
    @Column(length = 20)
    private String detail;

    @Column(nullable = false)
    private Boolean isRead = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
