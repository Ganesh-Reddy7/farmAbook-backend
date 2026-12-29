package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.weather.dto.WeatherDTO.Day;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Hour;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Now;
import com.farmabook.farmAbook.weather.enums.Sky;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Forecasts of open-meteo.com. It only learns a rounded position, never who asks. */
@Component
public class WeatherFeedClient {

    static final int PAST_DAYS = 7;
    static final int DAYS = 10;

    private final RestClient client;
    private final String url;
    private final String key;

    public WeatherFeedClient(@Value("${weather.feed.url}") String url, @Value("${weather.feed.api-key:}") String key) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(5));
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(requests).build();
        this.url = url.trim();
        this.key = key.trim();
    }

    Forecast fetch(double latitude, double longitude) {
        UriComponentsBuilder address = UriComponentsBuilder.fromUriString(url)
                .queryParam("latitude", latitude).queryParam("longitude", longitude)
                .queryParam("timezone", "Asia/Kolkata")
                .queryParam("past_days", PAST_DAYS).queryParam("forecast_days", DAYS)
                .queryParam("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,"
                        + "weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m")
                .queryParam("hourly", "temperature_2m,relative_humidity_2m,precipitation_probability,precipitation,"
                        + "weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,is_day")
                .queryParam("daily", "temperature_2m_max,temperature_2m_min,precipitation_sum,"
                        + "precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,sunrise,sunset,"
                        + "uv_index_max,et0_fao_evapotranspiration");
        if (!key.isEmpty()) address.queryParam("apikey", key);
        JsonNode answer = client.get().uri(address.build().toUri()).retrieve().body(JsonNode.class);
        if (answer == null) throw new IllegalStateException("Empty forecast");
        return parse(answer, LocalDateTime.now(WeatherService.INDIA));
    }

    static Forecast parse(JsonNode answer, LocalDateTime loadedAt) {
        List<Hour> hours = new ArrayList<>();
        JsonNode h = answer.path("hourly");
        for (int i = 0; i < h.path("time").size(); i++) {
            // The last hours of the longest forecast can be empty
            if (!h.path("temperature_2m").path(i).isNumber()) continue;
            double rain = number(h, "precipitation", i);
            int chance = (int) number(h, "precipitation_probability", i);
            int cloud = (int) number(h, "cloud_cover", i);
            LocalDateTime time = LocalDateTime.parse(h.path("time").path(i).asText());
            hours.add(new Hour(time, number(h, "temperature_2m", i), (int) number(h, "relative_humidity_2m", i), chance,
                    rain, cloud, number(h, "wind_speed_10m", i), number(h, "wind_gusts_10m", i),
                    skyOf((int) number(h, "weather_code", i), cloud, rain, chance),
                    number(h, "is_day", i) == 1));
        }
        List<Day> days = new ArrayList<>();
        Map<LocalDate, Double> used = new HashMap<>();
        JsonNode d = answer.path("daily");
        for (int i = 0; i < d.path("time").size(); i++) {
            if (!d.path("temperature_2m_max").path(i).isNumber()) continue;
            LocalDate date = LocalDate.parse(d.path("time").path(i).asText());
            double rain = number(d, "precipitation_sum", i);
            int chance = (int) number(d, "precipitation_probability_max", i);
            days.add(new Day(date, skyOfDay(date, hours, rain, chance), number(d, "temperature_2m_min", i),
                    number(d, "temperature_2m_max", i), chance, rain, number(d, "wind_speed_10m_max", i),
                    number(d, "wind_gusts_10m_max", i), LocalDateTime.parse(d.path("sunrise").path(i).asText()),
                    LocalDateTime.parse(d.path("sunset").path(i).asText()), number(d, "uv_index_max", i)));
            used.put(date, number(d, "et0_fao_evapotranspiration", i));
        }
        JsonNode c = answer.path("current");
        if (hours.isEmpty() || days.isEmpty() || !c.path("temperature_2m").isNumber()) {
            throw new IllegalStateException("The forecast has no values");
        }
        int cloud = c.path("cloud_cover").asInt();
        double rain = c.path("precipitation").asDouble();
        Now now = new Now(c.path("temperature_2m").asDouble(), c.path("apparent_temperature").asDouble(),
                c.path("relative_humidity_2m").asInt(), rain, cloud, c.path("wind_speed_10m").asDouble(),
                c.path("wind_gusts_10m").asDouble(), c.path("wind_direction_10m").asInt(),
                skyOf(c.path("weather_code").asInt(), cloud, rain, rain > 0 ? 100 : 0), c.path("is_day").asInt() == 1);
        return new Forecast(loadedAt, now, hours, days, used);
    }

    private static double number(JsonNode values, String name, int i) {
        return values.path(name).path(i).asDouble();
    }

    /** The numbers are the weather codes of the WMO. */
    static Sky skyOf(int code, int cloud, double rain, int chance) {
        boolean wet = rain >= 0.3 || chance >= 25; // a drop nobody expects is not worth rain clouds
        if (code >= 95 && wet) return Sky.STORM;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return Sky.SNOW;
        if ((code == 65 || code == 67 || code == 82) && wet) return Sky.HEAVY_RAIN;
        if ((code >= 61 && code <= 66 || code == 80 || code == 81) && wet) return Sky.RAIN;
        if (code >= 51 && code <= 57 && wet) return Sky.DRIZZLE;
        if (code == 45 || code == 48) return Sky.FOG;
        return cloud < 25 ? Sky.CLEAR : cloud < 70 ? Sky.PARTLY_CLOUDY : Sky.CLOUDY;
    }

    /** What the day is like as a whole: one cloudy hour does not make a cloudy day. */
    private static Sky skyOfDay(LocalDate date, List<Hour> hours, double rain, int chance) {
        List<Hour> day = hours.stream().filter(h -> h.time().toLocalDate().equals(date)).toList();
        if (rain >= 1 && chance >= 30) {
            if (day.stream().anyMatch(h -> h.sky() == Sky.STORM)) return Sky.STORM;
            if (day.stream().anyMatch(h -> h.sky() == Sky.SNOW)) return Sky.SNOW;
            return rain >= 35 ? Sky.HEAVY_RAIN : rain >= 2.5 ? Sky.RAIN : Sky.DRIZZLE;
        }
        double cloud = day.stream().filter(Hour::day).mapToInt(Hour::cloud).average().orElse(0);
        return cloud < 25 ? Sky.CLEAR : cloud < 70 ? Sky.PARTLY_CLOUDY : Sky.CLOUDY;
    }
}
