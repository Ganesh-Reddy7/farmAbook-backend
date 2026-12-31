package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.exchange.service.ItemCalendar;
import com.farmabook.farmAbook.exchange.service.ItemPlans;
import com.farmabook.farmAbook.tractor.repository.MachineOfferRepository;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Keeps the own work and Rent & Buy apart: a machine cannot be at a farmer who rents it and at a job. */
@Component
public class MachineRents implements ItemPlans {

    private final MachineOfferRepository offerRepository;
    private final TractorScheduleRepository scheduleRepository;

    public MachineRents(MachineOfferRepository offerRepository, TractorScheduleRepository scheduleRepository) {
        this.offerRepository = offerRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Override
    public boolean isNeeded(UUID itemId, LocalDate from, LocalDate to) {
        return offerRepository.findById(itemId)
                .map(o -> scheduleRepository.existsPlanned(o.getTractorId(), o.getEquipmentId(),
                        from.atStartOfDay(), to.plusDays(1).atStartOfDay()))
                .orElse(false);
    }

    /** Whether one of the two is rented out on this day. Each can be null. */
    public boolean isAway(UUID ownerId, Long tractorId, UUID equipmentId, LocalDate day) {
        return find(List.of(ownerId), day, day).stream()
                .anyMatch(r -> r.getTractorId() != null && r.getTractorId().equals(tractorId)
                        || r.getEquipmentId() != null && r.getEquipmentId().equals(equipmentId));
    }

    List<MachineOfferRepository.Rent> find(Collection<UUID> ownerIds, LocalDate from, LocalDate to) {
        return offerRepository.findRents(ownerIds, from, to, ItemCalendar.today());
    }
}
