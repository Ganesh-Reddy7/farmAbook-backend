package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.livestock.entity.Listing;
import com.farmabook.farmAbook.livestock.entity.LivestockBreed;
import com.farmabook.farmAbook.livestock.entity.LivestockKind;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.repository.LivestockBreedRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockKindRepository;
import com.farmabook.farmAbook.livestock.repository.Nearby;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What is the same for animals and wanted posts: kind, breed, place, and how long they are shown. */
@Component
class ListingRules {

    static final int DAYS_SHOWN = 30;

    private final LivestockKindRepository kindRepository;
    private final LivestockBreedRepository breedRepository;
    private final PincodeService pincodeService;
    private final UserRepository userRepository;

    ListingRules(LivestockKindRepository kindRepository, LivestockBreedRepository breedRepository,
                 PincodeService pincodeService, UserRepository userRepository) {
        this.kindRepository = kindRepository;
        this.breedRepository = breedRepository;
        this.pincodeService = pincodeService;
        this.userRepository = userRepository;
    }

    User requireUser(UUID userId) {
        return userRepository.findByUserId(userId).filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    void begin(Listing listing, UUID userId) {
        listing.setOwnerId(userId);
        listing.setOwnerName(requireUser(userId).getUsername());
        listing.setExpiresOn(IndiaTime.today().plusDays(DAYS_SHOWN));
    }

    void apply(Listing listing, String kindCode, String breedCode, int quantity, String pincode) {
        LivestockKind kind = kindRepository.findById(kindCode).filter(LivestockKind::getIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Kind not found"));
        LivestockBreed breed = breedCode == null ? null : breedRepository.findById(breedCode)
                .filter(b -> b.getIsActive() && b.getKindCode().equals(kindCode))
                .orElseThrow(() -> new ResourceNotFoundException("Breed not found"));
        listing.setKind(kind);
        listing.setBreed(breed);
        listing.setQuantity(quantity);
        listing.setPincode(pincodeService.require(pincode));
    }

    /** Shown again for the full time, from today. */
    void renew(Listing listing) {
        requireOpen(listing);
        listing.setExpiresOn(IndiaTime.today().plusDays(DAYS_SHOWN));
        listing.setIsEndTold(false);
        if (listing.getStatus() == ListingStatus.EXPIRED) listing.setStatus(ListingStatus.ACTIVE);
    }

    /** By the owner: show, hide or close it. What ended is renewed instead. */
    void setStatus(Listing listing, ListingStatus status) {
        requireOpen(listing);
        if (status == ListingStatus.REMOVED) throw new AccessDeniedException("Only an admin removes listings");
        if (status == ListingStatus.EXPIRED || status != ListingStatus.CLOSED
                && LivestockMapper.statusOf(listing) == ListingStatus.EXPIRED) {
            throw new BusinessRuleException("This listing has ended. Please renew it first");
        }
        listing.setStatus(status);
    }

    static void requireOpen(Listing listing) {
        if (!ListingStatus.OPEN.contains(listing.getStatus())) {
            throw new BusinessRuleException("This listing was already taken off");
        }
    }

    static boolean isShown(Listing listing) {
        return LivestockMapper.statusOf(listing) == ListingStatus.ACTIVE;
    }

    static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    /** The distances of what was found, in the order in which it was found. */
    static Map<UUID, Double> distances(List<Nearby> found) {
        Map<UUID, Double> distances = new LinkedHashMap<>();
        found.forEach(n -> distances.put(n.getId(), n.getDistance()));
        return distances;
    }
}
