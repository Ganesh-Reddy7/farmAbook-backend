package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StorageBookingRepository extends JpaRepository<StorageBooking, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('storage_booking_number_seq')")
    long nextNumber();

    List<StorageBooking> findByStorage_IdInAndStatusIn(
            Collection<UUID> storageIds, Collection<StorageBookingStatus> statuses);

    @EntityGraph(attributePaths = {"storage.type", "storage.pincode"})
    Page<StorageBooking> findByFarmerIdAndStatusIn(
            UUID farmerId, Collection<StorageBookingStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"storage.type", "storage.pincode"})
    Page<StorageBooking> findByStorage_OwnerIdAndStatusIn(
            UUID ownerId, Collection<StorageBookingStatus> statuses, Pageable pageable);

    boolean existsByStorage_IdAndFarmerId(UUID storageId, UUID farmerId);

    long countByFarmerIdAndStatus(UUID farmerId, StorageBookingStatus status);

    /** What the owner has to answer. */
    @Query("""
            select count(b) from StorageBooking b
            where b.storage.ownerId = :ownerId
              and (b.status = 'REQUESTED' or (b.status = 'STORED' and b.extraMonths is not null))""")
    long countToAnswer(UUID ownerId);

    /** Requests without an answer, and what was agreed but never brought. */
    @Query("""
            select b.id from StorageBooking b
            where (b.status = 'REQUESTED' and b.answerBy < :now) or (b.status = 'ACCEPTED' and b.fromDay < :forgotten)""")
    List<UUID> findForgotten(LocalDateTime now, LocalDate forgotten);

    @Query("""
            select b.id from StorageBooking b
            where b.status = 'STORED'
              and ((b.toDay < :today and (b.lateTold is null or b.lateTold <> b.toDay))
                or (b.toDay between :today and :soon and (b.dueTold is null or b.dueTold <> b.toDay)))""")
    List<UUID> findToRemind(LocalDate today, LocalDate soon);

    @Query("""
            select b.id from StorageBooking b join User u on u.userId = b.farmerId or u.userId = b.storage.ownerId
            where u.isActive = false and b.status in ('REQUESTED', 'ACCEPTED')""")
    List<UUID> findOfClosedAccounts();
}
