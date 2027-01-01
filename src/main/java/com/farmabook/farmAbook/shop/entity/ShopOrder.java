package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.shop.enums.OrderStatus;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Goods of one shop for one farmer. Names and prices stay as they were when it was ordered. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_orders")
public class ShopOrder {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long orderNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false, updatable = false)
    private Shop shop;

    /** The answered enquiry it comes from, or null. */
    @Column(updatable = false)
    private UUID enquiryId;

    @Column(nullable = false, updatable = false)
    private UUID farmerId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false, length = 20)
    private String farmerPhone;

    @Column(nullable = false)
    private Boolean isDelivery;

    /** Where it goes, only for a delivery. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode")
    private Pincode pincode;

    @Column(length = 300)
    private String place;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryCharge = BigDecimal.ZERO;

    /** With the delivery. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    private LocalDateTime paidAt;

    @Column(length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrderStatus status = OrderStatus.PLACED;

    @Column(length = 300)
    private String reasonNote;

    @Column(nullable = false)
    private LocalDateTime answerBy;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("position")
    @BatchSize(size = 50)
    private List<ShopOrderLine> lines = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
