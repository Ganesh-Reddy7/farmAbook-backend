package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.exchange.dto.ItemDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.repository.ExchangePhotoRepository;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Items for lists, with their first photo. */
@Component
class ItemMapper {

    private final ExchangePhotoRepository photoRepository;

    ItemMapper(ExchangePhotoRepository photoRepository) {
        this.photoRepository = photoRepository;
    }

    /** The first photo of each item. Items without one are missing. */
    Map<UUID, UUID> firstPhotos(Collection<UUID> itemIds) {
        if (itemIds.isEmpty()) return Map.of();
        return photoRepository.findInfo(itemIds).stream().collect(Collectors.toMap(
                ExchangePhotoRepository.Info::getItemId, ExchangePhotoRepository.Info::getId, (first, next) -> first));
    }

    static ItemDTO toDTO(ExchangeItem i, Integer distanceKm, UUID photoId, long requests) {
        return new ItemDTO(i.getId(), i.getKind().getCode(), i.getKind().getName().text(), i.getTitle(),
                i.getCondition(), i.getQuantity(), i.getRentPrice(), i.getSalePrice(), i.getIsNegotiable(),
                region(i.getPincode()), distanceKm, photoId, i.getStatus(), requests, i.getCreatedAt());
    }

    static String region(Pincode pincode) {
        return pincode.getPlace() + ", " + pincode.getDistrict();
    }
}
