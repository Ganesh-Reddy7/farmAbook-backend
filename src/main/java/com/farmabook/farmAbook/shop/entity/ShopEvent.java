package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.shop.enums.ShopEventType;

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
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/** A step of an order or enquiry, and the notice about it for the other side. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_events")
public class ShopEvent {

    @Id
    @UuidGenerator
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShopEventType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    private UUID orderId;

    private UUID enquiryId;

    private UUID productId;

    /** The product, licence or order it is about. */
    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false)
    private UUID recipientId;

    /** The other side. */
    @Column(length = 150)
    private String person;

    @Column(nullable = false)
    private Boolean isRead = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
