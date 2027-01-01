package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.shop.enums.LabelColour;
import com.farmabook.farmAbook.shop.enums.ProductStatus;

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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_products")
public class ShopProduct {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false, updatable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_code", nullable = false)
    private ShopCategory category;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 100)
    private String brand;

    /** Active ingredient, grade or variety. */
    @Column(length = 200)
    private String composition;

    @Column(length = 2000)
    private String description;

    /** Crops, pests or work. */
    @Column(length = 300)
    private String usedFor;

    /** What one is, such as "50 kg bag". */
    @Column(nullable = false, length = 60)
    private String pack;

    /** The printed highest price. */
    @Column(precision = 12, scale = 2)
    private BigDecimal mrp;

    /** Null when farmers have to ask. */
    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stock;

    /** The farmer must come, as for subsidised fertilizer. */
    @Column(nullable = false)
    private Boolean pickupOnly;

    private LocalDate expiresOn;

    /** Of a pesticide, so that farmers can check it. */
    @Column(length = 60)
    private String registrationNo;

    @Enumerated(EnumType.STRING)
    @Column(length = 6)
    private LabelColour labelColour;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ProductStatus status = ProductStatus.ACTIVE;

    @Column(length = 300)
    private String statusNote;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public boolean isExpired(LocalDate today) {
        return expiresOn != null && !expiresOn.isAfter(today);
    }
}
