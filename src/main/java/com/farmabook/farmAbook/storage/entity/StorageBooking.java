package com.farmabook.farmAbook.storage.entity;

import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;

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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Goods of a farmer in a storage. Prices stay as they were when the space was asked for. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "storage_bookings")
public class StorageBooking {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long bookingNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "storage_id", nullable = false, updatable = false)
    private Storage storage;

    @Column(nullable = false, updatable = false)
    private UUID farmerId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false, length = 20)
    private String farmerPhone;

    @Column(nullable = false, length = 100)
    private String goods;

    /** As the farmer said, and as weighed once the goods are there. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    private Integer bags;

    @Column(nullable = false)
    private LocalDate fromDay;

    @Column(nullable = false)
    private Short months;

    /** The last day. */
    @Column(nullable = false)
    private LocalDate toDay;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(precision = 10, scale = 2)
    private BigDecimal handling;

    /** For the months agreed. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal takenOut = BigDecimal.ZERO;

    @Column(length = 60)
    private String lot;

    private LocalDateTime storedAt;

    /** Months the farmer asked to stay longer, until the owner answers. */
    private Short extraMonths;

    @Column(precision = 14, scale = 2)
    private BigDecimal finalAmount;

    private LocalDateTime paidAt;

    @Column(length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StorageBookingStatus status = StorageBookingStatus.REQUESTED;

    @Column(length = 300)
    private String reasonNote;

    @Column(nullable = false)
    private LocalDateTime answerBy;

    /** The last day both sides were reminded of, so that a longer time is reminded of again. */
    private LocalDate dueTold;

    private LocalDate lateTold;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** Quintals that are still there. */
    public BigDecimal getRemaining() {
        return quantity.subtract(takenOut);
    }

    /** Sets the days and what they cost. */
    public void setTime(LocalDate from, int months) {
        this.fromDay = from;
        this.months = (short) months;
        this.toDay = from.plusMonths(months).minusDays(1);
        this.amount = costOf(months);
    }

    /** Rent for so many months, with the handling. */
    public BigDecimal costOf(int months) {
        BigDecimal each = price.multiply(BigDecimal.valueOf(months)).add(handling == null ? BigDecimal.ZERO : handling);
        return each.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
    }

    /** What is to be paid when the rest is taken out on this day. Every month that has begun counts. */
    public BigDecimal dueOn(LocalDate day) {
        int begun = day.isBefore(fromDay) ? 1 : (int) ChronoUnit.MONTHS.between(fromDay, day) + 1;
        return costOf(Math.max(months, begun));
    }
}
