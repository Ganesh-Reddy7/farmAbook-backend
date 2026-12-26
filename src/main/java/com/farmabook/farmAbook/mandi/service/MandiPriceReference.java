package com.farmabook.farmAbook.mandi.service;

import com.farmabook.farmAbook.mandi.repository.MandiPriceRepository;
import com.farmabook.farmAbook.market.service.PriceReference;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Gives the E-Market the mandi prices of the last week. */
@Component
public class MandiPriceReference implements PriceReference {

    private static final int DAYS = 7;

    private final MandiPriceRepository priceRepository;

    public MandiPriceReference(MandiPriceRepository priceRepository) {
        this.priceRepository = priceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Figures> find(UUID cropId, UUID stateId) {
        priceRepository.planEachQuery();
        MandiPriceRepository.CropFigures found =
                priceRepository.findCropFigures(cropId, stateId, LocalDate.now().minusDays(DAYS));
        return found.getSamples() == 0 ? Optional.empty()
                : Optional.of(new Figures(found.getLow(), found.getMiddle(), found.getHigh(), found.getSamples()));
    }
}
