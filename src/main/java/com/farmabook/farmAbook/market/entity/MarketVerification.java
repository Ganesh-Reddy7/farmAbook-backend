package com.farmabook.farmAbook.market.entity;

import com.farmabook.farmAbook.market.enums.VerificationDocument;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** An identity document waiting for a decision. The row is deleted with it. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_verifications")
public class MarketVerification {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 20)
    private VerificationDocument documentType;

    @Column(nullable = false)
    private byte[] document;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;
}
