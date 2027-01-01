package com.farmabook.farmAbook.shop.entity;

import com.farmabook.farmAbook.shop.enums.LicenceStatus;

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
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_licences")
public class ShopLicence {

    /** For licences that do not end, so that every active one has a day. */
    public static final LocalDate NO_END = LocalDate.of(9999, 12, 31);

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false, updatable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_code", nullable = false, updatable = false)
    private ShopLicenceType type;

    @Column(nullable = false, length = 60)
    private String number;

    /** Null when it does not end. */
    private LocalDate validUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LicenceStatus status = LicenceStatus.PENDING;

    @Column(length = 300)
    private String statusNote;

    /**
     * Farmers see the products of this licence until this day. It stays while a renewed licence waits for an admin.
     * Null before the first approval and when it was stopped.
     */
    private LocalDate activeUntil;

    /** The last day the owner was reminded of. */
    private LocalDate endTold;

    @Column(nullable = false)
    private LocalDateTime submittedAt;
}
