package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.weather.dto.WeatherDTO.Day;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Hour;
import com.farmabook.farmAbook.weather.enums.Sky;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reads a real answer of open-meteo.com, loaded on 29 December 2026. */
class WeatherFeedTest {

    static JsonNode answer() throws Exception {
        return new ObjectMapper().readTree(WeatherFeedTest.class.getResourceAsStream("/weather/open-meteo.json"));
    }

    static Forecast forecast() throws Exception {
        return WeatherFeedClient.parse(answer(), LocalDateTime.of(2026, 12, 29, 10, 45));
    }

    @Test
    void readsARealAnswer() throws Exception {
        Forecast forecast = forecast();
        assertThat(forecast.days()).hasSize(WeatherFeedClient.PAST_DAYS + WeatherFeedClient.DAYS);
        assertThat(forecast.hours()).hasSize(24 * 17);
        Day today = forecast.daysFrom(LocalDate.of(2026, 12, 29)).get(0);
        assertThat(today.max()).isBetween(25.0, 35.0);
        assertThat(today.min()).isLessThan(today.max());
        assertThat(today.sunrise().getHour()).isEqualTo(6);
        assertThat(forecast.now().humidity()).isBetween(20, 100);
        assertThat(forecast.used().get(today.date())).isBetween(1.0, 8.0);
        Hour noon = forecast.hoursBetween(today.date().atTime(12, 0), today.date().atTime(13, 0)).get(0);
        assertThat(noon.day()).isTrue();
        assertThat(noon.temperature()).isGreaterThan(today.min());
    }

    @Test
    void anAnswerWithoutValuesIsAnError() {
        assertThatThrownBy(() -> WeatherFeedClient.parse(new ObjectMapper().createObjectNode(), LocalDateTime.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void namesTheSky() {
        assertThat(WeatherFeedClient.skyOf(3, 10, 0, 0)).as("the cloud cover says more than the code").isEqualTo(Sky.CLEAR);
        assertThat(WeatherFeedClient.skyOf(0, 90, 0, 0)).isEqualTo(Sky.CLOUDY);
        assertThat(WeatherFeedClient.skyOf(63, 90, 3, 80)).isEqualTo(Sky.RAIN);
        assertThat(WeatherFeedClient.skyOf(82, 90, 12, 80)).isEqualTo(Sky.HEAVY_RAIN);
        assertThat(WeatherFeedClient.skyOf(95, 90, 5, 80)).isEqualTo(Sky.STORM);
        assertThat(WeatherFeedClient.skyOf(51, 50, 0.1, 5)).as("a drop nobody expects").isEqualTo(Sky.PARTLY_CLOUDY);
        assertThat(WeatherFeedClient.skyOf(45, 100, 0, 0)).isEqualTo(Sky.FOG);
        assertThat(WeatherFeedClient.skyOf(73, 100, 1, 90)).isEqualTo(Sky.SNOW);
    }
}
