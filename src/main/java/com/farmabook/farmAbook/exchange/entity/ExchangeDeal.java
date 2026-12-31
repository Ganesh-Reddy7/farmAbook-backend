package com.farmabook.farmAbook.exchange.entity;

import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.DealType;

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
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** One farmer rents or buys an item of another. Names, phones and prices stay as they were when it was asked for. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exchange_deals")
public class ExchangeDeal {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long dealNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private ExchangeItem item;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 5)
    private DealType type;

    @Column(nullable = false, updatable = false)
    private UUID takerId;

    @Column(nullable = false, length = 150)
    private String takerName;

    @Column(nullable = false, length = 20)
    private String takerPhone;

    @Column(nullable = false, length = 20)
    private String ownerPhone;

    @Column(nullable = false)
    private Integer quantity;

    /** Only for renting, as the last day. */
    private LocalDate fromDay;

    private LocalDate toDay;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(precision = 14, scale = 2)
    private BigDecimal deposit;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    /** What was really paid, known at the end. */
    @Column(precision = 14, scale = 2)
    private BigDecimal finalAmount;

    private LocalDateTime paidAt;

    @Column(length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 11)
    private DealStatus status = DealStatus.REQUESTED;

    /** Why it was declined or cancelled. */
    @Column(length = 300)
    private String reasonNote;

    /** After this a request that nobody answered expires. */
    @Column(nullable = false)
    private LocalDateTime answerBy;

    private LocalDateTime acceptedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public boolean isRent() {
        return type == DealType.RENT;
    }
}
