package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Place;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.PlaceKind;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.Plan;
import com.farmabook.farmAbook.weather.dto.WeatherDTO.PlanKind;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Harvests and tractor jobs of the farmer within the forecast, and whether rain disturbs them. */
@Component
public class WeatherPlans {

    private final ParcelCropCycleRepository cycles;
    private final TractorScheduleRepository jobs;
    private final CropNameService cropNames;

    public WeatherPlans(ParcelCropCycleRepository cycles, TractorScheduleRepository jobs, CropNameService cropNames) {
        this.cycles = cycles;
        this.jobs = jobs;
        this.cropNames = cropNames;
    }

    @Transactional(readOnly = true)
    public List<Plan> of(Farmer farmer, Place place, Forecast forecast, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalDate last = forecast.days().get(forecast.days().size() - 1).date();
        Stream<Plan> harvests = cycles.findByParcel_Farmer_FarmerIdAndIsActiveTrue(farmer.getFarmerId()).stream()
                .filter(c -> c.getExpectedHarvestDate() != null && c.getActualHarvestDate() == null)
                .filter(c -> !c.getExpectedHarvestDate().isBefore(today) && !c.getExpectedHarvestDate().isAfter(last))
                // Only crops that grow in the place that is shown
                .filter(c -> c.getParcel().getSubDistrict() == null ? place.kind() == PlaceKind.HOME
                        : c.getParcel().getSubDistrict().getId().equals(place.subDistrictId()))
                .map(c -> new Plan(PlanKind.HARVEST, cropNames.displayName(c.getCrop(), c.getParcel().getState()), null,
                        c.getExpectedHarvestDate().atStartOfDay(),
                        FarmAdvisor.rainAtHarvest(forecast, c.getExpectedHarvestDate(), today)))
                .distinct();
        // A job has no place of its own, so it counts for where the farmer lives
        Stream<Plan> work = place.kind() != PlaceKind.HOME ? Stream.empty()
                : jobs.findByFarmerIdAndStatusOrderByScheduleDateTimeAsc(farmer.getId(), TractorScheduleStatus.PENDING)
                .stream().filter(j -> j.getScheduleDateTime() != null && j.getScheduleDateTime().isAfter(now)
                        && !j.getScheduleDateTime().toLocalDate().isAfter(last))
                .map(j -> new Plan(PlanKind.JOB, j.getJobType(), j.getClientDisplayName(), j.getScheduleDateTime(),
                        FarmAdvisor.rainAtJob(forecast, j.getScheduleDateTime())));
        return Stream.concat(harvests, work).sorted(Comparator.comparing(Plan::time)).toList();
    }
}
