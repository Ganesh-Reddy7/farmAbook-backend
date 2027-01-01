package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.enums.PriceUnit;
import com.farmabook.farmAbook.booking.enums.WeatherRule;
import com.farmabook.farmAbook.booking.repository.ServiceWorkRepository;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Day;
import com.farmabook.farmAbook.weather.dto.WorkWeatherDTO;
import com.farmabook.farmAbook.weather.dto.WorkWeatherDTO.Risk;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What the weather at a PIN code means for the work of a service, at the times of a provider. */
@Service
public class WorkWeatherService {

    private static final int MOST_TIMES = 48;

    /** One time of the day, as "06:00-08:00". */
    private static final String TIME = "([01]\\d|2[0-3]):[0-5]\\d";

    private record Span(LocalTime start, LocalTime end) {
    }

    private final ServiceWorkRepository works;
    private final PincodeService pincodes;
    private final ForecastStore forecasts;

    public WorkWeatherService(ServiceWorkRepository works, PincodeService pincodes, ForecastStore forecasts) {
        this.works = works;
        this.pincodes = pincodes;
        this.forecasts = forecasts;
    }

    public WorkWeatherDTO getWorkWeather(String workCode, String pincode, String times) {
        ServiceWork work = works.findById(workCode).orElseThrow(() -> new ResourceNotFoundException("Service not found"));
        List<Span> spans = spansOf(times);
        WeatherRule rule = work.getWeatherRule();
        if (rule == null) return new WorkWeatherDTO(null, null, List.of());

        Pincode place = pincodes.require(pincode);
        Forecast forecast = forecasts.get(place.getLatitude().doubleValue(), place.getLongitude().doubleValue());
        LocalDateTime now = LocalDateTime.now(WeatherService.INDIA);
        boolean people = isByHand(work);
        List<Risk> risks = new ArrayList<>();
        LocalDate last = now.toLocalDate();
        for (Day day : forecast.daysFrom(now.toLocalDate())) {
            last = day.date();
            for (Span span : spans) {
                WorkAdvisor.riskOf(forecast, rule, people, day.date(), span.start(), span.end(), now).ifPresent(risks::add);
            }
        }
        return new WorkWeatherDTO(rule, last, risks);
    }

    static boolean isByHand(ServiceWork work) {
        return work.getUnit() == PriceUnit.WORKER_DAY;
    }

    private static List<Span> spansOf(String times) {
        String[] parts = times.split(",");
        if (parts.length > MOST_TIMES || !Arrays.stream(parts).allMatch(p -> p.matches(TIME + "-" + TIME))) {
            throw new BusinessRuleException("The time is not valid");
        }
        return Arrays.stream(parts).distinct().map(p -> p.split("-"))
                .map(p -> new Span(LocalTime.parse(p[0]), LocalTime.parse(p[1]))).toList();
    }
}
