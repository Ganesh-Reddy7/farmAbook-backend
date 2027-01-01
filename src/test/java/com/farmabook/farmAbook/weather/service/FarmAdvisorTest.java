package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.booking.enums.WeatherRule;
import com.farmabook.farmAbook.weather.dto.HeavyRainDTO;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.*;
import com.farmabook.farmAbook.weather.dto.WorkWeatherDTO;
import com.farmabook.farmAbook.weather.enums.*;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class FarmAdvisorTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);
    private static final LocalDateTime EARLY = TODAY.atTime(5, 30);

    /** Seven past days and ten to come, all mild and dry, before the changes. */
    private final Map<LocalDateTime, Hour> hours = new TreeMap<>();
    private final Map<LocalDate, UnaryOperator<Day>> days = new HashMap<>();

    FarmAdvisorTest() {
        for (LocalDateTime t = TODAY.minusDays(7).atStartOfDay(); t.isBefore(TODAY.plusDays(10).atStartOfDay()); t = t.plusHours(1)) {
            hours.put(t, new Hour(t, 28, 50, 0, 0, 10, 8, 15, Sky.CLEAR, t.getHour() >= 7 && t.getHour() < 18));
        }
    }

    private void hour(LocalDateTime time, double temperature, int humidity, int chance, double rain, double wind) {
        hours.put(time, new Hour(time, temperature, humidity, chance, rain, 50, wind, wind * 1.5,
                rain > 0 ? Sky.RAIN : Sky.CLEAR, true));
    }

    private void rain(LocalDateTime from, int count, double each) {
        for (int i = 0; i < count; i++) hour(from.plusHours(i), 25, 90, 80, each, 8);
    }

    private Forecast forecast() {
        List<Day> list = new ArrayList<>();
        Map<LocalDate, Double> used = new HashMap<>();
        for (LocalDate d = TODAY.minusDays(7); d.isBefore(TODAY.plusDays(10)); d = d.plusDays(1)) {
            LocalDate date = d;
            List<Hour> ofDay = hours.values().stream().filter(h -> h.time().toLocalDate().equals(date)).toList();
            Day day = new Day(d, Sky.CLEAR, 18, 30, Forecast.chanceOf(ofDay), Forecast.rainOf(ofDay), 10, 20,
                    d.atTime(6, 40), d.atTime(17, 50), 6);
            list.add(days.getOrDefault(d, x -> x).apply(day));
            used.put(d, 4.0);
        }
        return new Forecast(EARLY, null, List.copyOf(hours.values()), list, used);
    }

    private Work work(FarmWork work, int day, LocalDateTime now) {
        return FarmAdvisor.works(forecast(), now).stream()
                .filter(w -> w.work() == work && w.date().equals(TODAY.plusDays(day))).findFirst().orElseThrow();
    }

    @Test
    void aMildDryDayIsGoodForEverything() {
        assertThat(FarmAdvisor.works(forecast(), EARLY)).hasSize(9).allMatch(w -> w.blocker() == null);
        assertThat(work(FarmWork.SPRAYING, 0, EARLY).from()).isEqualTo(TODAY.atTime(7, 0));
        assertThat(work(FarmWork.SPRAYING, 0, EARLY).until()).isEqualTo(TODAY.atTime(18, 0));
        assertThat(work(FarmWork.HARVEST, 0, EARLY).from()).isEqualTo(TODAY.atTime(9, 0));
    }

    @Test
    void workEndsWithTheLight() {
        days.put(TODAY, d -> new Day(d.date(), d.sky(), d.min(), d.max(), d.rainChance(), d.rain(), d.wind(), d.gust(),
                d.sunrise(), TODAY.atTime(18, 5), d.uv()));
        assertThat(work(FarmWork.SPRAYING, 0, EARLY).until()).isEqualTo(TODAY.atTime(18, 0));
    }

    @Test
    void onlyWhatIsLeftOfTodayCounts() {
        assertThat(work(FarmWork.SPRAYING, 0, TODAY.atTime(14, 20)).from()).isEqualTo(TODAY.atTime(14, 0));
        assertThat(work(FarmWork.SPRAYING, 0, TODAY.atTime(20, 0)).blocker()).isEqualTo(WorkBlocker.LATE);
        assertThat(work(FarmWork.SPRAYING, 1, TODAY.atTime(20, 0)).blocker()).isNull();
    }

    @Test
    void noSprayingBeforeRainOrInWind() {
        rain(TODAY.atTime(14, 0), 2, 3);
        Work spraying = work(FarmWork.SPRAYING, 0, EARLY);
        assertThat(spraying.from()).isEqualTo(TODAY.atTime(7, 0));
        assertThat(spraying.until()).as("it needs four dry hours").isEqualTo(TODAY.atTime(11, 0));
        for (int h = 0; h < 24; h++) hour(TODAY.plusDays(1).atTime(h, 0), 28, 50, 0, 0, 22);
        assertThat(work(FarmWork.SPRAYING, 1, EARLY).blocker()).isEqualTo(WorkBlocker.WIND);
        assertThat(work(FarmWork.PLOUGHING, 1, EARLY).blocker()).isNull();
    }

    @Test
    void harvestNeedsDryAirAndPloughingDrySoil() {
        rain(TODAY.atTime(0, 0), 5, 6); // 30 mm in the night
        assertThat(work(FarmWork.PLOUGHING, 0, EARLY).blocker()).isEqualTo(WorkBlocker.WET_SOIL);
        assertThat(work(FarmWork.HARVEST, 0, EARLY).from()).isEqualTo(TODAY.atTime(11, 0));
        for (int h = 0; h < 24; h++) hour(TODAY.plusDays(2).atTime(h, 0), 24, 88, 10, 0, 5);
        assertThat(work(FarmWork.HARVEST, 2, EARLY).blocker()).isEqualTo(WorkBlocker.HUMID);
    }

    @Test
    void warnsOnceForEachKindOnItsWorstDay() {
        assertThat(FarmAdvisor.warnings(forecast(), TODAY)).isEmpty();
        days.put(TODAY.plusDays(1), d -> day(d, 41, 70, 80));
        days.put(TODAY.plusDays(2), d -> day(d, 44, 120, 90));
        days.put(TODAY.plusDays(3), d -> day(d, 30, 200, 20)); // unlikely
        days.put(TODAY.plusDays(8), d -> day(d, 47, 0, 0)); // too far away
        assertThat(FarmAdvisor.warnings(forecast(), TODAY)).containsExactly(
                new Warning(WarningKind.HEAVY_RAIN, TODAY.plusDays(2), 120),
                new Warning(WarningKind.HEAT, TODAY.plusDays(2), 44));
    }

    private static Day day(Day d, double max, double rain, int chance) {
        return new Day(d.date(), d.sky(), d.min(), max, chance, rain, d.wind(), d.gust(), d.sunrise(), d.sunset(), d.uv());
    }

    @Test
    void findsTheNextRain() {
        assertThat(FarmAdvisor.nextRain(forecast(), EARLY)).isNull();
        assertThat(FarmAdvisor.dryDays(forecast(), TODAY)).isEqualTo(10);
        rain(TODAY.plusDays(1).atTime(15, 0), 2, 2);
        rain(TODAY.plusDays(1).atTime(18, 0), 1, 1); // after a pause of one hour
        rain(TODAY.plusDays(1).atTime(22, 0), 1, 1); // another one
        Rain rain = FarmAdvisor.nextRain(forecast(), EARLY);
        assertThat(rain.from()).isEqualTo(TODAY.plusDays(1).atTime(15, 0));
        assertThat(rain.until()).isEqualTo(TODAY.plusDays(1).atTime(19, 0));
        assertThat(rain.amount()).isEqualTo(5);
        assertThat(FarmAdvisor.dryDays(forecast(), TODAY)).isEqualTo(1);
    }

    @Test
    void comparesTheRainWithWhatCropsUse() {
        assertThat(FarmAdvisor.water(forecast(), TODAY)).isEqualTo(new Water(WaterState.DRY, 0, 28, 0));
        rain(TODAY.minusDays(3).atTime(10, 0), 5, 6);
        assertThat(FarmAdvisor.water(forecast(), TODAY).state()).isEqualTo(WaterState.ENOUGH);
        rain(TODAY.plusDays(2).atTime(10, 0), 3, 5);
        assertThat(FarmAdvisor.water(forecast(), TODAY)).isEqualTo(new Water(WaterState.RAIN_COMING, 30, 28, 15));
    }

    @Test
    void rainDisturbsPlans() {
        rain(TODAY.plusDays(4).atTime(10, 0), 3, 5);
        Forecast f = forecast();
        assertThat(FarmAdvisor.rainAtHarvest(f, TODAY.plusDays(5), TODAY)).isEqualTo(TODAY.plusDays(4));
        assertThat(FarmAdvisor.rainAtHarvest(f, TODAY.plusDays(6), TODAY)).isNull();
        assertThat(FarmAdvisor.rainAtJob(f, TODAY.plusDays(4).atTime(8, 30))).isEqualTo(TODAY.plusDays(4));
        assertThat(FarmAdvisor.rainAtJob(f, TODAY.plusDays(4).atTime(14, 0))).isNull();
    }

    @Test
    void onlyHeavyRainThatIsStillToComeCounts() {
        assertThat(FarmAdvisor.heavyRain(forecast(), EARLY)).isNull();
        rain(TODAY.plusDays(2).atTime(10, 0), 8, 10); // too far away
        assertThat(FarmAdvisor.heavyRain(forecast(), EARLY)).isNull();
        rain(TODAY.plusDays(1).atTime(15, 0), 7, 10);
        assertThat(FarmAdvisor.heavyRain(forecast(), EARLY))
                .isEqualTo(new HeavyRainDTO(TODAY.plusDays(1), TODAY.plusDays(1).atTime(15, 0), 70));
        rain(TODAY.atTime(2, 0), 8, 10); // almost over at half past five
        assertThat(FarmAdvisor.heavyRain(forecast(), EARLY).date()).isEqualTo(TODAY.plusDays(1));
        assertThat(FarmAdvisor.heavyRain(forecast(), TODAY.atTime(0, 30)).date()).isEqualTo(TODAY);
    }

    private Optional<WorkWeatherDTO.Risk> risk(WeatherRule rule, boolean people, int day, int from, int until) {
        return WorkAdvisor.riskOf(forecast(), rule, people, TODAY.plusDays(day), LocalTime.of(from, 0),
                LocalTime.of(until, 0), EARLY);
    }

    private WorkRisk kind(WeatherRule rule, int from, int until) {
        return risk(rule, false, 1, from, until).map(WorkWeatherDTO.Risk::kind).orElse(null);
    }

    @Test
    void goodWeatherDisturbsNoBookedWork() {
        for (WeatherRule rule : WeatherRule.values()) {
            assertThat(risk(rule, true, 1, 8, 12)).as(rule.name()).isEmpty();
        }
        assertThat(risk(WeatherRule.SPRAYING, false, 20, 8, 12)).as("after the forecast").isEmpty();
    }

    @Test
    void rainDisturbsWorkDifferently() {
        rain(TODAY.plusDays(1).atTime(12, 0), 2, 1);
        var spray = risk(WeatherRule.SPRAYING, false, 1, 8, 10).orElseThrow();
        assertThat(spray.kind()).as("washes it off soon after").isEqualTo(WorkRisk.RAIN);
        assertThat(spray.from()).isEqualTo(TODAY.plusDays(1).atTime(12, 0));
        assertThat(spray.value()).isEqualTo(1);
        assertThat(spray.sure()).isTrue();
        assertThat(kind(WeatherRule.SPRAYING, 6, 8)).isNull();
        assertThat(kind(WeatherRule.HARVEST, 15, 17)).as("the crop is still wet").isEqualTo(WorkRisk.RAIN);
        assertThat(kind(WeatherRule.SOIL, 8, 10)).isNull();
        assertThat(kind(WeatherRule.GOODS, 11, 13)).isEqualTo(WorkRisk.RAIN);
        assertThat(kind(WeatherRule.OUTDOOR, 11, 13)).isEqualTo(WorkRisk.RAIN);
        assertThat(kind(WeatherRule.PLANTING, 11, 14)).as("a little rain is fine").isNull();
        assertThat(kind(WeatherRule.MACHINE, 11, 14)).isNull();
    }

    @Test
    void heavyRainDisturbsEverythingAndLeavesWetSoil() {
        rain(TODAY.plusDays(1).atTime(4, 0), 3, 8);
        assertThat(kind(WeatherRule.PLANTING, 6, 8)).isEqualTo(WorkRisk.HEAVY_RAIN);
        assertThat(kind(WeatherRule.MACHINE, 6, 8)).isEqualTo(WorkRisk.HEAVY_RAIN);
        assertThat(kind(WeatherRule.SOIL, 10, 12)).isEqualTo(WorkRisk.WET_SOIL);
        assertThat(kind(WeatherRule.GOODS, 10, 12)).isNull();
        LocalDateTime noon = TODAY.plusDays(1).atTime(12, 0);
        hours.put(noon, new Hour(noon, 28, 80, 70, 1, 90, 20, 50, Sky.STORM, true));
        assertThat(kind(WeatherRule.MACHINE, 11, 14)).isEqualTo(WorkRisk.STORM);
    }

    @Test
    void windHeatAndDampAirCountFromHalfOfTheTime() {
        LocalDate day = TODAY.plusDays(1);
        hour(day.atTime(8, 0), 28, 85, 0, 0, 25);
        assertThat(kind(WeatherRule.SPRAYING, 8, 11)).isNull();
        assertThat(kind(WeatherRule.SPRAYING, 8, 10)).isEqualTo(WorkRisk.WIND);
        assertThat(kind(WeatherRule.FLYING, 8, 10)).isEqualTo(WorkRisk.WIND);
        assertThat(kind(WeatherRule.HARVEST, 8, 10)).isEqualTo(WorkRisk.HUMID);
        for (int h = 12; h < 16; h++) hour(day.atTime(h, 0), 41, 30, 0, 0, 5);
        assertThat(kind(WeatherRule.OUTDOOR, 12, 16)).as("a machine").isNull();
        assertThat(risk(WeatherRule.OUTDOOR, true, 1, 12, 16).orElseThrow().value()).isEqualTo(41);
    }

    @Test
    void farDaysAreNotSure() {
        rain(TODAY.plusDays(8).atTime(8, 0), 4, 2);
        assertThat(risk(WeatherRule.GOODS, false, 8, 8, 10).orElseThrow().sure()).isFalse();
    }
}
