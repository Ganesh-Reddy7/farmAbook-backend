package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.booking.service.OtherWork;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Tells the bookings when the planned jobs of the Tractor module need the tractors. */
@Component
public class TractorTimes implements OtherWork {

    /** A planned job has no end. An acre takes about an hour, and at least the way there takes time too. */
    private static final int MINUTES_PER_ACRE = 60;
    private static final int SHORTEST = 60;
    private static final int LONGEST = 12 * 60;

    private final TractorRepository tractorRepository;
    private final TractorScheduleRepository scheduleRepository;

    public TractorTimes(TractorRepository tractorRepository, TractorScheduleRepository scheduleRepository) {
        this.tractorRepository = tractorRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Override
    public String serviceType() {
        return BookingJobs.SERVICE;
    }

    @Override
    public Map<UUID, Machines> find(Collection<UUID> providerIds, LocalDateTime from, LocalDateTime to) {
        Map<UUID, List<Job>> jobs = scheduleRepository.findPlanned(providerIds, from, to).stream()
                .collect(Collectors.groupingBy(TractorScheduleRepository.Planned::getUserId, Collectors.mapping(
                        p -> new Job(p.getTractorId(), p.getStart(), endOf(p.getStart(), p.getAcres())),
                        Collectors.toList())));
        Map<UUID, Machines> result = new HashMap<>();
        tractorRepository.countActive(providerIds).forEach(owned -> result.put(owned.getUserId(),
                new Machines((int) owned.getTractors(), jobs.getOrDefault(owned.getUserId(), List.of()))));
        return result;
    }

    static LocalDateTime endOf(LocalDateTime start, BigDecimal acres) {
        long minutes = Math.round(acres.doubleValue() * MINUTES_PER_ACRE);
        return start.plusMinutes(Math.max(SHORTEST, Math.min(LONGEST, minutes)));
    }
}
