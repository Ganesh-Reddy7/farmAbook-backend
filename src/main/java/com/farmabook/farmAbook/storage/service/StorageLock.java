package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.entity.StorageBooking;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The row of the storage is the only lock of this module. Every change of a storage or of one of its bookings starts
 * here, so the same space is never promised twice.
 */
@Component
class StorageLock {

    private final EntityManager entityManager;

    StorageLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Reads it again, as it can have changed since it was loaded in this transaction. */
    Storage lock(UUID storageId) {
        Storage storage = entityManager.find(Storage.class, storageId);
        if (storage == null) throw new ResourceNotFoundException("Storage not found");
        entityManager.refresh(storage, LockModeType.PESSIMISTIC_WRITE);
        return storage;
    }

    StorageBooking lockBooking(UUID bookingId) {
        StorageBooking booking = entityManager.find(StorageBooking.class, bookingId);
        if (booking == null) throw new ResourceNotFoundException("Booking not found");
        lock(booking.getStorage().getId());
        entityManager.refresh(booking);
        return booking;
    }
}
