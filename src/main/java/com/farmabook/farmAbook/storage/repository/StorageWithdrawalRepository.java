package com.farmabook.farmAbook.storage.repository;

import com.farmabook.farmAbook.storage.entity.StorageWithdrawal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StorageWithdrawalRepository extends JpaRepository<StorageWithdrawal, UUID> {

    List<StorageWithdrawal> findByBookingIdOrderByCreatedAt(UUID bookingId);
}
