package com.farmabook.farmAbook.booking.repository;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.BookingStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceBookingRepository extends JpaRepository<ServiceBooking, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('service_booking_number_seq')")
    long nextNumber();

    /** Every change of a booking starts here, so two people cannot change it at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from ServiceBooking b where b.id = :id")
    Optional<ServiceBooking> lock(UUID id);

    @EntityGraph(attributePaths = {"offering.provider.base", "offering.type", "work", "pincode", "trip.toPincode"})
    Page<ServiceBooking> findByFarmerIdAndStatusIn(UUID farmerId, Collection<BookingStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"offering.provider.base", "offering.type", "work", "pincode", "trip.toPincode"})
    Page<ServiceBooking> findByOffering_Provider_UserIdAndStatusIn(
            UUID providerId, Collection<BookingStatus> statuses, Pageable pageable);

    /** What takes the times of these offerings. */
    @Query("""
            select b from ServiceBooking b
            where b.offering.id in :offeringIds and b.status in :statuses and b.day <= :to and b.lastDay >= :from""")
    List<ServiceBooking> findInPeriod(
            Collection<UUID> offeringIds, Collection<BookingStatus> statuses, LocalDate from, LocalDate to);

    long countByFarmerIdAndStatus(UUID farmerId, BookingStatus status);

    long countByFarmerIdAndStatusIn(UUID farmerId, Collection<BookingStatus> statuses);

    long countByOffering_Provider_UserIdAndStatusIn(UUID providerId, Collection<BookingStatus> statuses);

    /** Also those that began before this day and go on. */
    @Query("""
            select count(b) from ServiceBooking b
            where b.offering.provider.userId = :providerId and b.status in :statuses
              and b.day <= :day and b.lastDay >= :day""")
    long countOn(
            UUID providerId, LocalDate day, Collection<BookingStatus> statuses);

    interface Earned {
        long getJobs();
        BigDecimal getAmount();
        BigDecimal getUnpaid();
    }

    @Query("""
            select count(b) as jobs, coalesce(sum(b.finalAmount), 0) as amount,
                   coalesce(sum(case when b.paidAt is null then b.finalAmount else 0 end), 0) as unpaid
            from ServiceBooking b
            where b.offering.provider.userId = :providerId and b.status = 'COMPLETED' and b.day >= :from""")
    Earned sumEarned(UUID providerId, LocalDate from);

    @Query("select b.id from ServiceBooking b where b.status = 'REQUESTED' and b.answerBy < :now")
    List<UUID> findUnanswered(LocalDateTime now);

    @Query("select b.id from ServiceBooking b where b.status in ('ACCEPTED', 'STARTED') and b.lastDay < :before")
    List<UUID> findForgotten(LocalDate before);

    /** Open bookings that begin on these days, with what is needed to ask for their weather. */
    @EntityGraph(attributePaths = {"work", "pincode"})
    @Query("""
            select b from ServiceBooking b
            where b.status in ('REQUESTED', 'ACCEPTED') and b.day between :from and :to and b.work.weatherRule is not null""")
    List<ServiceBooking> findBeginning(LocalDate from, LocalDate to);

    interface OfClosedAccount {
        UUID getId();
        boolean getOfFarmer();
    }

    @Query("""
            select b.id as id, (u.userId = b.farmerId) as ofFarmer
            from ServiceBooking b join User u on u.userId = b.farmerId or u.userId = b.offering.provider.userId
            where b.status in ('REQUESTED', 'ACCEPTED', 'STARTED') and u.isActive = false""")
    List<OfClosedAccount> findOfClosedAccounts();
}
