package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.weather.dto.WorkWeatherDTO.Risk;
import com.farmabook.farmAbook.weather.enums.WorkRisk;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/** Looks every hour at the weather of the bookings of the next days. */
@Slf4j
@Component
public class BookingWeatherJob {

    private final ServiceBookingRepository bookings;
    private final ForecastStore forecasts;
    private final BookingWeatherService service;

    public BookingWeatherJob(ServiceBookingRepository bookings, ForecastStore forecasts, BookingWeatherService service) {
        this.bookings = bookings;
        this.forecasts = forecasts;
        this.service = service;
    }

    /** The forecast is asked outside of a transaction. One failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT6M", fixedDelayString = "PT1H")
    public void check() {
        LocalDateTime now = LocalDateTime.now(WeatherService.INDIA);
        LocalDate today = now.toLocalDate();
        int failed = 0;
        for (ServiceBooking booking : bookings.findBeginning(today, today.plusDays(WorkAdvisor.SURE_DAYS))) {
            if (!booking.begins().isAfter(now)) continue;
            try {
                service.update(booking, worstOf(booking, now));
            } catch (RuntimeException e) {
                failed++;
                log.debug("No weather for service booking {}", booking.getId(), e);
            }
        }
        if (failed > 0) log.warn("Could not check the weather of {} service bookings", failed);
    }

    private WorkRisk worstOf(ServiceBooking booking, LocalDateTime now) {
        Pincode place = booking.getPincode();
        Forecast forecast = forecasts.get(place.getLatitude().doubleValue(), place.getLongitude().doubleValue());
        boolean people = WorkWeatherService.isByHand(booking.getWork());
        return booking.getDay().datesUntil(booking.lastDay().plusDays(1))
                .map(day -> WorkAdvisor.riskOf(forecast, booking.getWork().getWeatherRule(), people, day,
                        booking.getStartTime(), booking.getEndTime(), now))
                .flatMap(Optional::stream).filter(Risk::sure).map(Risk::kind)
                // Damp air comes with many mornings and dries up
                .filter(kind -> kind != WorkRisk.HUMID)
                .min(WorkRisk::compareTo).orElse(null);
    }
}
