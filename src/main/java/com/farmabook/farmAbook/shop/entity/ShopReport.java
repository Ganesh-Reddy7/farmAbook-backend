package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.shop.enums.ReportReason;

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

/** A farmer tells admins that a product is not right. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_reports")
public class ShopReport {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false)
    private UUID productId;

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
