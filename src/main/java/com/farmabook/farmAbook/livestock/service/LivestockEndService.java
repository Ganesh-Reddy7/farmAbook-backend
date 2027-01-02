package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.livestock.entity.Listing;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Ends listings nobody renewed, and tells their owners before. */
@Service
public class LivestockEndService {

    /** Days before the end at which the owner is told. */
    static final int DAYS_BEFORE = 3;

    private final LivestockLock lock;
    private final LivestockNotices notices;

    public LivestockEndService(LivestockLock lock, LivestockNotices notices) {
        this.lock = lock;
        this.notices = notices;
    }

    @Transactional
    public void checkAnimal(UUID animalId) {
        check(lock.animal(animalId));
    }

    @Transactional
    public void checkWanted(UUID wantedId) {
        check(lock.wanted(wantedId));
    }

    private void check(Listing listing) {
        ListingStatus now = LivestockMapper.statusOf(listing);
        if (now == ListingStatus.EXPIRED && listing.getStatus() != ListingStatus.EXPIRED) {
            listing.setStatus(ListingStatus.EXPIRED);
            notices.aboutListing(LivestockEventType.ENDED, listing);
        } else if (now == ListingStatus.ACTIVE && !listing.getIsEndTold()
                && !listing.getExpiresOn().isAfter(IndiaTime.today().plusDays(DAYS_BEFORE))) {
            listing.setIsEndTold(true);
            notices.aboutListing(LivestockEventType.ENDING, listing);
        }
    }
}
