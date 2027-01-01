package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.shop.entity.ShopCategory;
import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.entity.ShopLicenceType;
import com.farmabook.farmAbook.shop.repository.ShopLicenceRepository;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** What a shop may sell. */
@Component
class ShopLicences {

    private final ShopLicenceRepository licenceRepository;

    ShopLicences(ShopLicenceRepository licenceRepository) {
        this.licenceRepository = licenceRepository;
    }

    /** Codes of the licences that count today. */
    Set<String> activeOf(UUID shopId) {
        return licenceRepository.findByShop_Id(shopId).stream().filter(ShopLicences::isActive)
                .map(l -> l.getType().getCode()).collect(Collectors.toSet());
    }

    static boolean isActive(ShopLicence licence) {
        return licence.getActiveUntil() != null && !licence.getActiveUntil().isBefore(ShopClock.today());
    }

    static boolean covers(Set<String> active, ShopCategory category) {
        return active.contains(ShopLicenceType.BUSINESS)
                && (category.getLicenceCode() == null || active.contains(category.getLicenceCode()));
    }
}
