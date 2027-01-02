package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The row of the animal is the only lock for it and all its requests, so nothing is sold twice. Wanted posts have a
 * lock of their own. Every change starts here.
 */
@Component
class LivestockLock {

    private final EntityManager entityManager;

    LivestockLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    LivestockAnimal animal(UUID animalId) {
        return lock(LivestockAnimal.class, animalId, "Animal not found");
    }

    LivestockWanted wanted(UUID wantedId) {
        return lock(LivestockWanted.class, wantedId, "Wanted post not found");
    }

    LivestockRequest request(UUID requestId) {
        LivestockRequest request = entityManager.find(LivestockRequest.class, requestId);
        if (request == null) throw new ResourceNotFoundException("Request not found");
        animal(request.getAnimal().getId());
        entityManager.refresh(request);
        return request;
    }

    /** Reads it again, as it can have changed since it was loaded in this transaction. */
    private <T> T lock(Class<T> type, UUID id, String missing) {
        T found = entityManager.find(type, id);
        if (found == null) throw new ResourceNotFoundException(missing);
        entityManager.refresh(found, LockModeType.PESSIMISTIC_WRITE);
        return found;
    }
}
