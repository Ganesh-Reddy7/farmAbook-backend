package com.farmabook.farmAbook.market.entity;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.market.enums.OrderStatus;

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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** An order of one crop from one state. Its items split it over the farmers. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "market_orders")
public class MarketOrder {

    @Id
    @UuidGenerator
    private UUID id;

    /** Short number for people, set by the database. */
    @Generated(event = EventType.INSERT)
    @Column(name = "order_number", insertable = false, updatable = false)
    private Long orderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private MarketProfile buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id", nullable = false)
    private CropMetaData crop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", nullable = false)
    private State state;

    @Column(name = "delivery_address", nullable = false, length = 500)
    private String deliveryAddress;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    /** When the current step runs out, or null when it does not. */
    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<MarketOrderItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public void moveTo(OrderStatus status, LocalDateTime dueAt) {
        this.status = status;
        this.dueAt = dueAt;
    }

    /** Items that were not declined or cancelled. */
    public List<MarketOrderItem> liveItems() {
        return items.stream().filter(item -> item.getStatus().isLive()).toList();
    }

    public void updateTotal() {
        total = liveItems().stream().map(MarketOrderItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Set<UUID> sellerIds() {
        return items.stream().map(item -> item.getSeller().getUserId()).collect(Collectors.toSet());
    }
}
