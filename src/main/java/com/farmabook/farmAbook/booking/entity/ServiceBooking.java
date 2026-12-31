package com.farmabook.farmAbook.booking.entity;

import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.CancelReason;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** Times are those of India. Name, phone and price stay as they were when it was booked. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_bookings")
public class ServiceBooking {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Long bookingNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offering_id", nullable = false)
    private ServiceOffering offering;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_code", nullable = false)
    private ServiceWork work;

    @Column(nullable = false)
    private UUID farmerId;

    @Column(nullable = false, length = 150)
    private String farmerName;

    @Column(nullable = false, length = 20)
    private String farmerPhone;

    @Column(nullable = false)
    private LocalDate day;

    /** So many days in a row, each at the same time. */
    @Column(nullable = false)
    private Short days = 1;

    /** Worked out by the database, for queries. Use {@link #lastDay()}. */
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(insertable = false, updatable = false)
    private LocalDate lastDay;

    /** How many workers come, null when it is a machine. */
    private Short workers;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pincode", nullable = false)
    private Pincode pincode;

    /** Village and landmark. */
    @Column(nullable = false, length = 300)
    private String place;

    /** Null unless goods are taken somewhere. */
    @Embedded
    private Trip trip;

    @Column(length = 500)
    private String note;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    /** What was really done, known at the end. */
    @Column(precision = 10, scale = 2)
    private BigDecimal finalQuantity;

    @Column(precision = 14, scale = 2)
    private BigDecimal finalAmount;

    /** When the provider got the money. */
    private LocalDateTime paidAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BookingStatus status = BookingStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CancelReason reason;

    @Column(length = 300)
    private String reasonNote;

    /** After this a request that nobody answered expires. */
    @Column(nullable = false)
    private LocalDateTime answerBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public LocalDateTime begins() {
        return day.atTime(startTime);
    }

    public LocalDate lastDay() {
        return day.plusDays(days - 1);
    }

    /** So many of the machines or workers of the provider it takes. */
    public int places() {
        return workers == null ? 1 : workers;
    }

    public boolean isOn(LocalDate date) {
        return !date.isBefore(day) && !date.isAfter(lastDay());
    }

    public UUID providerId() {
        return offering.getProvider().getUserId();
    }
}
