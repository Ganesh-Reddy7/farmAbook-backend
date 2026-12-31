package com.farmabook.farmAbook.market.entity;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;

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

import java.math.BigDecimal;
import java.util.UUID;

/** The part of an order one farmer delivers. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_order_items")
public class MarketOrderItem {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private MarketOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", nullable = false)
    private MarketListing listing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id", nullable = false)
    private MarketProfile seller;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    /** Agreed when ordering. Later changes of the listing do not touch it. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(length = 100)
    private String variety;

    /** The promised quality, also kept as it was when ordering. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private QualityGrade grade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private OrderItemStatus status;

    /** The vehicle the farmer booked for it, also one that was declined or cancelled. Null without one. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transport_booking_id")
    private ServiceBooking transport;

    /** The farmer brings it, so the buyer does not have to collect it. */
    public boolean hasTransport() {
        return transport != null && switch (transport.getStatus()) {
            case ACCEPTED, STARTED, COMPLETED -> true;
            default -> false;
        };
    }
}
