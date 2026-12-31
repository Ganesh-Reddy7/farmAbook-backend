package com.farmabook.farmAbook.exchange.entity;

import com.farmabook.farmAbook.exchange.enums.ReportReason;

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

/** A farmer says that something is wrong with an item. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exchange_reports")
public class ExchangeReport {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false)
    private UUID itemId;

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
