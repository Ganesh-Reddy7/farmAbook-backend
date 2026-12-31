package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The row of the item is the only lock of this module. Every change of an item or of one of its deals starts here, so
 * the same piece is never promised twice.
 */
@Component
class ItemLock {

    private final EntityManager entityManager;

    ItemLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Reads it again, as it can have changed since it was loaded in this transaction. */
    ExchangeItem lock(UUID itemId) {
        ExchangeItem item = entityManager.find(ExchangeItem.class, itemId);
        if (item == null) throw new ResourceNotFoundException("Item not found");
        entityManager.refresh(item, LockModeType.PESSIMISTIC_WRITE);
        return item;
    }

    ExchangeDeal lockDeal(UUID dealId) {
        ExchangeDeal deal = entityManager.find(ExchangeDeal.class, dealId);
        if (deal == null) throw new ResourceNotFoundException("Deal not found");
        lock(deal.getItem().getId());
        entityManager.refresh(deal);
        return deal;
    }
}
