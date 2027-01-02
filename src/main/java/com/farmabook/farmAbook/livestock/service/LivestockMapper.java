package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.livestock.dto.AnimalDTO;
import com.farmabook.farmAbook.livestock.dto.WantedDTO;
import com.farmabook.farmAbook.livestock.entity.Listing;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.repository.LivestockPhotoRepository;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Listings as the app gets them. */
@Component
class LivestockMapper {

    private final LivestockPhotoRepository photoRepository;

    LivestockMapper(LivestockPhotoRepository photoRepository) {
        this.photoRepository = photoRepository;
    }

    /** The first photo of each animal. Animals without one are missing. */
    Map<UUID, UUID> firstPhotos(Collection<UUID> animalIds) {
        if (animalIds.isEmpty()) return Map.of();
        return photoRepository.findInfo(animalIds).stream().collect(Collectors.toMap(
                LivestockPhotoRepository.Info::getAnimalId, LivestockPhotoRepository.Info::getId, (first, next) -> first));
    }

    static AnimalDTO toDTO(LivestockAnimal a, Integer distanceKm, UUID photoId, long requests) {
        return new AnimalDTO(a.getId(), a.getKind().getCode(), a.getKind().getName().text(), breedName(a), a.getSex(),
                a.getAgeMonths(), a.getQuantity(), a.getPrice(), a.getPriceFor(), a.getIsNegotiable(),
                a.getMilkLitres(), a.getIsPregnant(), a.getHasCalf(), region(a.getPincode()), distanceKm, photoId,
                statusOf(a), a.getExpiresOn(), requests, a.getCreatedAt());
    }

    static WantedDTO toDTO(LivestockWanted w, UUID userId, Integer distanceKm) {
        boolean mine = w.getOwnerId().equals(userId);
        return new WantedDTO(w.getId(), w.getKind().getCode(), w.getKind().getName().text(),
                w.getBreed() == null ? null : w.getBreed().getCode(), breedName(w), w.getSex(), w.getQuantity(),
                w.getMaxPrice(), w.getMinMilk(), w.getRadiusKm(), w.getNote(), mine, w.getOwnerName(),
                region(w.getPincode()), mine ? null : distanceKm, statusOf(w), w.getExpiresOn(),
                mine ? w.getPincode().getPincode() : null, mine ? w.getStatusNote() : null, w.getCreatedAt());
    }

    static String breedName(Listing listing) {
        return listing.getBreed() == null ? null : listing.getBreed().getName().text();
    }

    /** The job that ends listings runs only every few minutes. */
    static ListingStatus statusOf(Listing listing) {
        boolean shown = listing.getStatus() == ListingStatus.ACTIVE || listing.getStatus() == ListingStatus.PAUSED;
        return shown && listing.getExpiresOn().isBefore(IndiaTime.today()) ? ListingStatus.EXPIRED : listing.getStatus();
    }

    static String region(Pincode pincode) {
        return pincode.getPlace() + ", " + pincode.getDistrict();
    }
}
