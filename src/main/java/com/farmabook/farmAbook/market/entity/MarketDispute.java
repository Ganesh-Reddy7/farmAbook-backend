package com.farmabook.farmAbook.market.entity;

import com.farmabook.farmAbook.market.enums.DisputeReason;
import com.farmabook.farmAbook.market.enums.DisputeStatus;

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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_disputes")
public class MarketDispute {

    @Id
    @Column(name = "order_id")
    private UUID orderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opened_by", nullable = false)
    private MarketProfile openedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DisputeReason reason;

    @Column(nullable = false, length = 1000)
    private String description;

    private byte[] photo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DisputeStatus status = DisputeStatus.OPEN;

    @Column(length = 500)
    private String resolution;

    @Column(name = "refund_amount", precision = 14, scale = 2)
    private BigDecimal refundAmount;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}
