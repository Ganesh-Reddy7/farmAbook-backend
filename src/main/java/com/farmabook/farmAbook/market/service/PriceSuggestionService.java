package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;
import com.farmabook.farmAbook.catalog.crop.repository.CropMspRepository;
import com.farmabook.farmAbook.market.dto.PriceSuggestionDTO;
import com.farmabook.farmAbook.market.enums.PriceBasis;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

/** A fair price from the mandis, from what was sold and what is on sale, never below the government's support price. */
@Service
public class PriceSuggestionService {

    private static final int ENOUGH = 3;
    private static final int SALES_DAYS = 60;

    private final MarketListingRepository listingRepository;
    private final CropMspRepository mspRepository;
    private final ObjectProvider<PriceReference> mandi;

    public PriceSuggestionService(MarketListingRepository listingRepository, CropMspRepository mspRepository,
                                  ObjectProvider<PriceReference> mandi) {
        this.mandi = mandi;
        this.listingRepository = listingRepository;
        this.mspRepository = mspRepository;
    }

    @Transactional(readOnly = true)
    public Optional<CropMsp> mspOf(UUID cropId) {
        return mspRepository.findFirstByCrop_IdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(cropId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public PriceSuggestionDTO suggest(UUID cropId, UUID stateId) {
        CropMsp msp = mspOf(cropId).orElse(null);
        return mandi(cropId, stateId)
                .or(() -> sales(cropId, stateId))
                .or(() -> listings(cropId, stateId))
                .map(found -> withMsp(found, msp))
                .orElseGet(() -> msp == null
                        ? new PriceSuggestionDTO(null, null, null, null, 0, null, null)
                        : new PriceSuggestionDTO(msp.getPrice(), null, null, PriceBasis.MSP, 0, msp.getPrice(), msp.getSeason()));
    }

    private Optional<PriceSuggestionDTO> mandi(UUID cropId, UUID stateId) {
        PriceReference reference = mandi.getIfAvailable();
        return reference == null ? Optional.empty()
                : firstWithEnough(PriceBasis.MANDI, stateId, state -> reference.find(cropId, state).orElse(null));
    }

    private Optional<PriceSuggestionDTO> sales(UUID cropId, UUID stateId) {
        LocalDateTime since = LocalDateTime.now().minusDays(SALES_DAYS);
        return firstWithEnough(PriceBasis.SALES, stateId, state -> figures(listingRepository.findSalePrices(cropId, state, since)));
    }

    private Optional<PriceSuggestionDTO> listings(UUID cropId, UUID stateId) {
        return firstWithEnough(PriceBasis.LISTINGS, stateId, state -> figures(listingRepository.findListingPrices(cropId, state)));
    }

    /** The state first, then all of India. */
    private Optional<PriceSuggestionDTO> firstWithEnough(PriceBasis basis, UUID stateId,
                                                         Function<UUID, PriceReference.Figures> find) {
        return Stream.of(Optional.ofNullable(stateId), Optional.<UUID>empty())
                .distinct()
                .map(state -> find.apply(state.orElse(null)))
                .filter(figures -> figures != null && figures.samples() >= ENOUGH)
                .findFirst()
                .map(f -> new PriceSuggestionDTO(f.middle(), f.low(), f.high(), basis, f.samples(), null, null));
    }

    private PriceReference.Figures figures(MarketListingRepository.PriceFigures f) {
        return new PriceReference.Figures(f.getLow(), f.getMiddle(), f.getHigh(), f.getSamples());
    }

    private PriceSuggestionDTO withMsp(PriceSuggestionDTO found, CropMsp msp) {
        BigDecimal suggested = found.suggested().setScale(0, RoundingMode.HALF_UP);
        if (msp != null) {
            suggested = suggested.max(msp.getPrice());
        }
        return new PriceSuggestionDTO(suggested, found.low(), found.high(), found.basis(), found.samples(),
                msp == null ? null : msp.getPrice(), msp == null ? null : msp.getSeason());
    }
}
