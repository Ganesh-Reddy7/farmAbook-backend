package com.farmabook.farmAbook.catalog.location.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.repository.PincodeRepository;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;

/** Finds PIN codes in our table. New ones are asked from the public API once and then kept. */
@Slf4j
@Service
public class PincodeService {

    private static final int SHORTEST_ROAD = 5;

    private final PincodeRepository repository;
    private final PincodeApiClient api;

    /** Mistyped PIN codes, so that they are not asked again and again. */
    private final Cache<String, Boolean> unknown =
            Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofHours(6)).build();

    public PincodeService(PincodeRepository repository, PincodeApiClient api) {
        this.repository = repository;
        this.api = api;
    }

    @Transactional
    public Optional<Pincode> find(String pincode) {
        if (pincode == null || !pincode.matches("[1-9]\\d{5}")) return Optional.empty();
        Optional<Pincode> known = repository.findById(pincode);
        if (known.isPresent() || unknown.getIfPresent(pincode) != null) return known;
        return ask(pincode);
    }

    @Transactional
    public Pincode require(String pincode) {
        return find(pincode).orElseThrow(() -> new BusinessRuleException("This PIN code was not found"));
    }

    /**
     * An estimate for the road, as the positions are only those of PIN codes: 30% more than the straight line, and some
     * km inside of one PIN code.
     */
    public static int roadKilometres(Pincode from, Pincode to) {
        return Math.max(SHORTEST_ROAD, (int) Math.round(from.distanceTo(to) * 1.3));
    }

    private Optional<Pincode> ask(String pincode) {
        Optional<PincodeApiClient.Place> found;
        try {
            found = api.find(pincode);
        } catch (RuntimeException e) {
            // Tried again the next time
            log.warn("The PIN code API does not answer: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
        PincodeRepository.Position middle = found.isEmpty() ? null : guessPosition(pincode);
        if (middle == null) {
            unknown.put(pincode, true);
            return Optional.empty();
        }
        PincodeApiClient.Place place = found.get();
        repository.add(pincode, place.place(), place.district(), place.state(), middle.getLatitude(), middle.getLongitude());
        return repository.findById(pincode);
    }

    /** The API has no position. The more digits two PIN codes share, the closer they are; three are one district. */
    private PincodeRepository.Position guessPosition(String pincode) {
        for (int digits = 5; digits >= 3; digits--) {
            PincodeRepository.Position middle = repository.findMiddle(pincode.substring(0, digits));
            if (middle.getLatitude() != null) return middle;
        }
        return null;
    }
}
