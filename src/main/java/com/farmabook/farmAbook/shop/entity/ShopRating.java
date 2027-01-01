package com.farmabook.farmAbook.shop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** What a farmer says about a shop, once per order. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_ratings")
public class ShopRating {

    @Id
    private UUID orderId;

    @Column(nullable = false)
    private UUID shopId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false)
    private Short stars;

    @Column(length = 500)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
