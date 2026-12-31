package com.farmabook.farmAbook.tractor.repository;

import com.farmabook.farmAbook.tractor.entity.TractorSchedule;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TractorScheduleRepository extends JpaRepository<TractorSchedule, Long> {

    @EntityGraph(attributePaths = "equipment")
    List<TractorSchedule> findByFarmerIdOrderByScheduleDateTimeAsc(Long farmerId);

    @EntityGraph(attributePaths = "equipment")
    List<TractorSchedule> findByFarmerIdAndStatusOrderByScheduleDateTimeAsc(
            Long farmerId,
            TractorScheduleStatus status
    );

    Optional<TractorSchedule> findByBookingId(UUID bookingId);

    interface Planned {
        UUID getUserId();
        Long getTractorId();
        LocalDateTime getStart();
        BigDecimal getAcres();
    }

    /** Unfinished work with a tractor that did not come from a booking. */
    @Query("""
            select f.user.userId as userId, s.tractorId as tractorId, s.scheduleDateTime as start, s.areaInAcres as acres
            from TractorSchedule s join Farmer f on f.id = s.farmerId
            where f.user.userId in :userIds and s.bookingId is null and s.tractorId is not null
              and s.status in ('PENDING', 'IN_PROGRESS', 'PAUSED') and s.scheduleDateTime >= :from and s.scheduleDateTime < :to""")
    List<Planned> findPlanned(Collection<UUID> userIds, LocalDateTime from, LocalDateTime to);

    /** Unfinished work with the tractor or the equipment, one of which is null. */
    @Query("""
            select count(s) > 0 from TractorSchedule s
            where (s.tractorId = :tractorId or s.equipment.id = :equipmentId)
              and s.status in ('PENDING', 'IN_PROGRESS', 'PAUSED') and s.scheduleDateTime >= :from and s.scheduleDateTime < :to""")
    boolean existsPlanned(Long tractorId, UUID equipmentId, LocalDateTime from, LocalDateTime to);

    /** Like {@link #findPlanned} for one farmer, with the jobs of all bookings but one. */
    @Query("""
            select s.tractorId as tractorId, s.scheduleDateTime as start, s.areaInAcres as acres
            from TractorSchedule s
            where s.farmerId = :farmerId and (s.bookingId is null or s.bookingId <> :butBooking) and s.tractorId is not null
              and s.status in ('PENDING', 'IN_PROGRESS', 'PAUSED') and s.scheduleDateTime >= :from and s.scheduleDateTime < :to""")
    List<Planned> findBusyTractors(Long farmerId, UUID butBooking, LocalDateTime from, LocalDateTime to);
}
