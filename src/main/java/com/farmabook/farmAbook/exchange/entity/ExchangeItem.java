package com.farmabook.farmAbook.exchange.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.exchange.enums.ItemCondition;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;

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
import java.time.LocalDateTime;
import java.util.UUID;

/** Something a farmer rents out, sells, or both. Prices are for one piece, the rent also for one day. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exchange_items")
public class ExchangeItem {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 150)
    private String ownerName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kind_code", nullable = false)
    private ExchangeKind kind;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_condition", nullable = false, length = 15)
    private ItemCondition condition;

    private Short boughtYear;

    /** Pieces the owner still has. Sold ones are taken off. */
    @Column(nullable = false)
    private Integer quantity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode pincode;

    /** Village and landmark, only for who the owner agreed with. */
    @Column(nullable = false, length = 300)
    private String place;

    /** Null when it is not for rent. */
    @Column(precision = 12, scale = 2)
    private BigDecimal rentPrice;

    @Column(precision = 12, scale = 2)
    private BigDecimal deposit;

    /** Null when it is not for sale. */
    @Column(precision = 12, scale = 2)
    private BigDecimal salePrice;

    @Column(nullable = false)
    private Boolean isNegotiable = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ItemStatus status = ItemStatus.ACTIVE;

    @Column(length = 300)
    private String statusNote;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
