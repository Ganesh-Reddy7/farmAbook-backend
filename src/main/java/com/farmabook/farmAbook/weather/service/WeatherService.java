package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.weather.dto.HeavyRainDTO;
import com.farmabook.farmAbook.weather.dto.WeatherDTO;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Hour;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.PastDay;
import com.farmabook.farmAbook.weather.service.WeatherPlaces.Spot;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class WeatherService {

    static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int HOURS = 48;

    private final FarmerAccessService farmerAccessService;
    private final WeatherPlaces places;
    private final ForecastStore forecasts;
    private final WeatherPlans plans;

    public WeatherService(FarmerAccessService farmerAccessService, WeatherPlaces places, ForecastStore forecasts,
                          WeatherPlans plans) {
        this.farmerAccessService = farmerAccessService;
        this.places = places;
        this.forecasts = forecasts;
        this.plans = plans;
    }

    /** For a mandal or a whole district, or without both for where the farmer lives. */
    public WeatherDTO getWeather(UUID userId, UUID subDistrictId, UUID districtId) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        List<Spot> own = places.ofFarmer(farmer.getFarmerId());
        boolean chosen = subDistrictId != null || districtId != null;
        if (!chosen && own.isEmpty()) throw new BusinessRuleException("Choose a place for the weather");
        Spot spot = !chosen ? own.get(0) : own.stream()
                .filter(s -> Objects.equals(s.place().subDistrictId(), subDistrictId)
                        && (subDistrictId != null || s.place().districtId().equals(districtId)))
                .findFirst().orElseGet(() -> places.find(subDistrictId, districtId));
        Forecast forecast = forecasts.get(spot.latitude(), spot.longitude());

        LocalDateTime now = LocalDateTime.now(INDIA);
        LocalDate today = now.toLocalDate();
        LocalDateTime thisHour = now.withMinute(0).withSecond(0).withNano(0);
        List<Hour> hours = forecast.hoursBetween(thisHour, thisHour.plusHours(HOURS));
        return new WeatherDTO(spot.place(), own.stream().map(Spot::place).toList(), forecast.loadedAt(), forecast.now(),
                hours, forecast.daysFrom(today),
                forecast.days().stream().filter(d -> d.date().isBefore(today))
                        .map(d -> new PastDay(d.date(), d.rain())).toList(),
                FarmAdvisor.nextRain(forecast, now), FarmAdvisor.dryDays(forecast, today),
                FarmAdvisor.warnings(forecast, today), FarmAdvisor.works(forecast, now),
                FarmAdvisor.water(forecast, today), plans.of(farmer, spot.place(), forecast, now));
    }

    /**
     * Heavy rain today or tomorrow, or null. Asked by phones without a login, so it only loads forecasts for places
     * with farmers. Otherwise anybody could use up the calls of the free service.
     */
    public HeavyRainDTO getHeavyRain(UUID subDistrictId, UUID districtId) {
        if (!places.hasFarmers(subDistrictId, districtId)) return null;
        Spot spot = places.find(subDistrictId, districtId);
        return FarmAdvisor.heavyRain(forecasts.get(spot.latitude(), spot.longitude()), LocalDateTime.now(INDIA));
    }
}
