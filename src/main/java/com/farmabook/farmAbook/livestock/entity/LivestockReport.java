package com.farmabook.farmAbook.livestock.entity;

import com.farmabook.farmAbook.livestock.enums.ReportReason;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/** A user says that something is wrong with an animal or a wanted post. One of the two is set. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "livestock_reports")
public class LivestockReport {

    @Id
    @UuidGenerator
    private UUID id;

    private UUID animalId;

    private UUID wantedId;

    @Column(nullable = false)
    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private ReportReason reason;

    @Column(length = 300)
    private String note;

    @Column(nullable = false)
    private Boolean isHandled = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
