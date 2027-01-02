package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.livestock.enums.LivestockEventType;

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

/** A step of a request or something about a listing, and the notice about it in one. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_events")
public class LivestockEvent {

    @Id
    @UuidGenerator
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LivestockEventType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private LivestockRequest request;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "animal_id")
    private LivestockAnimal animal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wanted_id")
    private LivestockWanted wanted;

    @Column(nullable = false)
    private UUID recipientId;

    /** The other side. */
    @Column(length = 150)
    private String person;

    @Column(nullable = false)
    private Boolean isRead = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
