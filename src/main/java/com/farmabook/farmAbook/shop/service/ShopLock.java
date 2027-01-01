package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopEnquiry;
import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.entity.ShopOrder;
import com.farmabook.farmAbook.shop.entity.ShopProduct;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The row of the shop is the only lock of this module. Every change of its products, orders and enquiries starts here,
 * so the same piece is never sold twice.
 */
@Component
class ShopLock {

    private final EntityManager entityManager;

    ShopLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Reads it again, as it can have changed since it was loaded in this transaction. */
    Shop lock(UUID shopId) {
        return refresh(Shop.class, shopId, "Shop", LockModeType.PESSIMISTIC_WRITE);
    }

    ShopProduct lockProduct(UUID productId) {
        lock(find(ShopProduct.class, productId, "Product").getShop().getId());
        return refresh(ShopProduct.class, productId, "Product", LockModeType.NONE);
    }

    ShopOrder lockOrder(UUID orderId) {
        lock(find(ShopOrder.class, orderId, "Order").getShop().getId());
        return refresh(ShopOrder.class, orderId, "Order", LockModeType.NONE);
    }

    ShopEnquiry lockEnquiry(UUID enquiryId) {
        lockProduct(find(ShopEnquiry.class, enquiryId, "Enquiry").getProduct().getId());
        return refresh(ShopEnquiry.class, enquiryId, "Enquiry", LockModeType.NONE);
    }

    ShopLicence lockLicence(UUID licenceId) {
        lock(find(ShopLicence.class, licenceId, "Licence").getShop().getId());
        return refresh(ShopLicence.class, licenceId, "Licence", LockModeType.NONE);
    }

    private <T> T find(Class<T> type, UUID id, String name) {
        T found = entityManager.find(type, id);
        if (found == null) throw new ResourceNotFoundException(name + " not found");
        return found;
    }

    private <T> T refresh(Class<T> type, UUID id, String name, LockModeType mode) {
        T found = find(type, id, name);
        entityManager.refresh(found, mode);
        return found;
    }
}
