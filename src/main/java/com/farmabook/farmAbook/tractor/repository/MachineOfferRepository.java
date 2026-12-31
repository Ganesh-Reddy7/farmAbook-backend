package com.farmabook.farmAbook.tractor.repository;

import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.tractor.entity.MachineOffer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MachineOfferRepository extends JpaRepository<MachineOffer, UUID> {

    /** What can be found in Rent & Buy, or is only paused. */
    @Query("""
            select o from MachineOffer o join ExchangeItem i on i.id = o.itemId
            where i.ownerId = :ownerId and i.status in ('ACTIVE', 'PAUSED')""")
    List<MachineOffer> findOpen(UUID ownerId);

    interface Rent {
        UUID getOwnerId();

        Long getTractorId();

        UUID getEquipmentId();

        LocalDate getFromDay();

        LocalDate getToDay();

        DealStatus getStatus();
    }

    /** Agreed rents that touch these days, and what did not come back in time. */
    @Query("""
            select i.ownerId as ownerId, o.tractorId as tractorId, o.equipmentId as equipmentId,
                   d.fromDay as fromDay, d.toDay as toDay, d.status as status
            from MachineOffer o join ExchangeDeal d on d.item.id = o.itemId join d.item i
            where i.ownerId in :ownerIds and d.type = 'RENT' and d.fromDay <= :to
              and ((d.status in ('ACCEPTED', 'HANDED_OVER') and d.toDay >= :from)
                or (d.status = 'HANDED_OVER' and :from <= :today))""")
    List<Rent> findRents(Collection<UUID> ownerIds, LocalDate from, LocalDate to, LocalDate today);
}
