package com.farmabook.farmAbook.weather.entity;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.weather.enums.WorkRisk;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** The worst weather already known for a booking at this time, so that nobody is told twice. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "booking_weather")
public class BookingWeather {

    @Id
    private UUID bookingId;

    @Column(nullable = false)
    private LocalDate day;

    @Column(nullable = false)
    private LocalTime startTime;

    /** Null while the weather is good. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private WorkRisk worst;

    public BookingWeather(ServiceBooking booking, WorkRisk worst) {
        this.bookingId = booking.getId();
        this.day = booking.getDay();
        this.startTime = booking.getStartTime();
        this.worst = worst;
    }

    public boolean isFor(ServiceBooking booking) {
        return day.equals(booking.getDay()) && startTime.equals(booking.getStartTime());
    }
}
