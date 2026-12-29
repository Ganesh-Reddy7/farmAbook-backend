package com.farmabook.farmAbook.weather.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.weather.dto.HeavyRainDTO;
import com.farmabook.farmAbook.weather.dto.WeatherDTO;
import com.farmabook.farmAbook.weather.service.WeatherService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    /** Weather and advice for a mandal or district, or for where the farmer lives. */
    @GetMapping
    public ResponseEntity<ApiResponse<WeatherDTO>> getWeather(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) UUID subDistrictId,
            @RequestParam(required = false) UUID districtId) {
        return ApiResponseUtil.success("Weather fetched successfully",
                weatherService.getWeather(userId, subDistrictId, districtId));
    }

    /**
     * Heavy rain today or tomorrow at a mandal or district, else null. Public: phones ask in the background, when the
     * login is over. The answer is the same for everybody.
     */
    @GetMapping("/heavy-rain")
    public ResponseEntity<ApiResponse<HeavyRainDTO>> getHeavyRain(
            @RequestParam(required = false) UUID subDistrictId, @RequestParam(required = false) UUID districtId) {
        return ApiResponseUtil.success("Heavy rain checked", weatherService.getHeavyRain(subDistrictId, districtId));
    }
}
