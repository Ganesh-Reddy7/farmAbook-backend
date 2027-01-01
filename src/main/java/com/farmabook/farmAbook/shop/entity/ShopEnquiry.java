package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.shop.enums.EnquiryStatus;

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

/** A farmer asks for the price of a tractor or machine. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_enquiries")
public class ShopEnquiry {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long enquiryNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private ShopProduct product;

    @Column(nullable = false, updatable = false)
    private UUID farmerId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false, length = 20)
    private String farmerPhone;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    private Boolean needsLoan;

    /** Wants to give an old machine in exchange. */
    @Column(nullable = false)
    private Boolean givesOld;

    @Column(length = 500)
    private String message;

    /** The answer, for one piece. */
    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @Column(length = 500)
    private String answer;

    private LocalDate validUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EnquiryStatus status = EnquiryStatus.OPEN;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
