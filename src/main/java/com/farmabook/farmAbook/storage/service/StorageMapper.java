package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.storage.dto.StorageCardDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.repository.StoragePhotoRepository;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Storages for lists, with their first photo. */
@Component
class StorageMapper {

    private final StoragePhotoRepository photoRepository;

    StorageMapper(StoragePhotoRepository photoRepository) {
        this.photoRepository = photoRepository;
    }

    /** The first photo of each storage. Those without one are missing. */
    Map<UUID, UUID> firstPhotos(Collection<UUID> storageIds) {
        if (storageIds.isEmpty()) return Map.of();
        return photoRepository.findInfo(storageIds).stream().collect(Collectors.toMap(
                StoragePhotoRepository.Info::getStorageId, StoragePhotoRepository.Info::getId, (first, next) -> first));
    }

    static StorageCardDTO toCard(Storage s, Integer distanceKm, BigDecimal free, UUID photoId) {
        return new StorageCardDTO(s.getId(), s.getType().getCode(), s.getType().getName().text(), s.getName(),
                s.getGoods(), region(s.getPincode()), distanceKm, s.getCapacity(), free.max(BigDecimal.ZERO), s.getPrice(),
                s.getTemperatureLow(), s.getTemperatureHigh(), s.getRating(), s.getRatingCount(), photoId, s.getStatus(),
                s.getIsOpen());
    }

    static String region(Pincode pincode) {
        return pincode.getPlace() + ", " + pincode.getDistrict();
    }

    static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
