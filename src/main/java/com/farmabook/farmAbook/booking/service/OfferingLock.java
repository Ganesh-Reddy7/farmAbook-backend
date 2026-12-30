package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Every change of an offering, and everything that takes one of its times, starts here: two farmers cannot get the
 * same time, and no counter is lost.
 */
@Component
class OfferingLock {

    private final EntityManager entityManager;

    OfferingLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Reads it again, as it can have changed since it was loaded in this transaction. */
    ServiceOffering lock(UUID id) {
        ServiceOffering offering = entityManager.find(ServiceOffering.class, id);
        if (offering == null) throw new ResourceNotFoundException("Service not found");
        entityManager.refresh(offering, LockModeType.PESSIMISTIC_WRITE);
        return offering;
    }
}
