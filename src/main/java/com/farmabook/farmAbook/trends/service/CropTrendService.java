package com.farmabook.farmAbook.trends.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.enums.Season;
import com.farmabook.farmAbook.mandi.service.CropPriceTrends;
import com.farmabook.farmAbook.mandi.service.CropPriceTrends.CropPrice;
import com.farmabook.farmAbook.trends.dto.CropTrendDTO;
import com.farmabook.farmAbook.trends.dto.CropTrendDTO.LevelDTO;
import com.farmabook.farmAbook.trends.dto.CropTrendsDTO;
import com.farmabook.farmAbook.trends.dto.CropTrendsDTO.PlaceDTO;
import com.farmabook.farmAbook.trends.dto.CropTrendsDTO.SownCropDTO;
import com.farmabook.farmAbook.trends.dto.DemandDTO;
import com.farmabook.farmAbook.trends.enums.AreaLevel;
import com.farmabook.farmAbook.trends.enums.TrendSource;
import com.farmabook.farmAbook.trends.repository.SownAreaRepository;
import com.farmabook.farmAbook.trends.repository.SownAreaRepository.OwnPlaces;
import com.farmabook.farmAbook.trends.repository.SownAreaRepository.Place;
import com.farmabook.farmAbook.trends.repository.SownAreaRepository.SownCrop;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What is sown around a farmer and how it sells. Only totals of several farmers ever leave this class. */
@Service
@Transactional(readOnly = true)
public class CropTrendService {

    /** With fewer farmers at a place, totals would tell what a neighbour has sown. */
    static final int FARMERS_PER_PLACE = 5;
    static final int FARMERS_PER_CROP = 3;

    /** @param farmers null for government figures, and when there are too few of them */
    private record Sown(boolean enough, Long farmers, List<SownCrop> crops) {

        BigDecimal share(SownCrop crop) {
            BigDecimal all = crops.stream().map(SownCrop::acres).reduce(BigDecimal.ZERO, BigDecimal::add);
            return crop.acres().multiply(BigDecimal.valueOf(100)).divide(all, 1, RoundingMode.HALF_UP);
        }

        Map<String, BigDecimal> shares() {
            return crops.stream().collect(Collectors.toMap(SownCrop::cropName, this::share));
        }
    }

    private static final Sown NOTHING = new Sown(false, null, List.of());

    private final SownAreaRepository areas;
    private final CropPriceTrends prices;
    private final CropMetaDataRepository crops;
    private final CropNameService cropNames;

    public CropTrendService(SownAreaRepository areas, CropPriceTrends prices, CropMetaDataRepository crops,
                            CropNameService cropNames) {
        this.areas = areas;
        this.prices = prices;
        this.crops = crops;
        this.cropNames = cropNames;
    }

    /**
     * @param level null for the mandal. When the farmer or the source has no such place, the next larger one.
     * @param year  null for the current one. The government figures are always the newest.
     */
    public CropTrendsDTO getTrends(UUID userId, TrendSource source, AreaLevel level, Integer year, Season season) {
        OwnPlaces own = areas.findOwnPlaces(userId).orElse(null);
        List<Place> places = places(own, source);
        AreaLevel wanted = level == null ? AreaLevel.SUB_DISTRICT : level;
        Place place = places.stream().filter(p -> p.level().compareTo(wanted) >= 0).findFirst().orElseThrow();
        Integer of = yearOf(source, year);
        Sown sown = of == null ? NOTHING : sown(source, place, of, season);
        Map<String, BigDecimal> before = of == null || !comparable(source, of, season) ? Map.of()
                : sown(source, place, of - 1, season).shares();
        UUID stateId = place.level() == AreaLevel.INDIA || own == null ? null : own.stateId();
        List<UUID> ids = sown.crops().stream().map(SownCrop::cropId).toList();
        Map<String, CropPrice> costs = prices.find(sown.crops().stream().map(SownCrop::cropName).toList(), stateId);
        Map<UUID, CropMetaData> known = crops.findAllById(ids).stream()
                .collect(Collectors.toMap(CropMetaData::getId, Function.identity()));
        return new CropTrendsDTO(source, place.level(), of, season, sown.enough(), sown.farmers(),
                places.stream().map(p -> new PlaceDTO(p.level(), p.name())).toList(),
                sown.crops().stream().map(c -> {
                    BigDecimal share = sown.share(c);
                    BigDecimal then = before.get(c.cropName());
                    return new SownCropDTO(c.cropId(), c.cropName(), cropNames.displayName(known.get(c.cropId()), null),
                            acres(c), share, c.farmers(), then, demand(costs.get(c.cropName()), share, then));
                }).toList());
    }

    /** One crop at all places of the farmer. */
    public CropTrendDTO getTrend(UUID userId, UUID cropId, TrendSource source, Integer year, Season season) {
        CropMetaData crop = crops.findById(cropId).orElseThrow(() -> new ResourceNotFoundException("Crop not found"));
        OwnPlaces own = areas.findOwnPlaces(userId).orElse(null);
        Integer of = yearOf(source, year);
        List<LevelDTO> levels = new ArrayList<>();
        BigDecimal share = null;
        BigDecimal before = null;
        for (Place place : places(own, source)) {
            Sown sown = of == null ? NOTHING : sown(source, place, of, season);
            SownCrop found = sown.crops().stream().filter(c -> c.cropName().equals(crop.getCropName())).findFirst().orElse(null);
            levels.add(found == null
                    ? new LevelDTO(place.level(), place.name(), null, null, null, null, sown.crops().size())
                    : new LevelDTO(place.level(), place.name(), acres(found), sown.share(found), found.farmers(),
                            sown.crops().indexOf(found) + 1, sown.crops().size()));
            // Prices are of the state, so the area that decides is too
            if (found != null && place.level() == (own == null ? AreaLevel.INDIA : AreaLevel.STATE)) {
                share = sown.share(found);
                before = comparable(source, of, season)
                        ? sown(source, place, of - 1, season).shares().get(crop.getCropName()) : null;
            }
        }
        UUID stateId = own == null ? null : own.stateId();
        return new CropTrendDTO(cropId, crop.getCropName(), cropNames.displayName(crop, null), source, of, levels,
                demand(prices.find(List.of(crop.getCropName()), stateId).get(crop.getCropName()), share, before),
                stateId, own == null ? null : own.state());
    }

    private Integer yearOf(TrendSource source, Integer year) {
        return switch (source) {
            case GOVERNMENT -> areas.findGovernmentYear().orElse(null);
            case AGRIVO -> year != null ? year : FinancialYear.of(LocalDate.now()).startYear();
        };
    }

    /** All seasons of a year that is not over cannot be compared with a full year. */
    private static boolean comparable(TrendSource source, int year, Season season) {
        return source == TrendSource.GOVERNMENT || season != null
                || year < FinancialYear.of(LocalDate.now()).startYear();
    }

    private Sown sown(TrendSource source, Place place, int year, Season season) {
        if (source == TrendSource.GOVERNMENT) {
            List<SownCrop> found = areas.findGovernment(place, year, season);
            return new Sown(!found.isEmpty(), null, found);
        }
        long farmers = areas.countFarmers(place, year, season);
        return farmers < FARMERS_PER_PLACE ? NOTHING
                : new Sown(true, farmers, areas.findRecorded(place, year, season, FARMERS_PER_CROP));
    }

    private static List<Place> places(OwnPlaces own, TrendSource source) {
        List<Place> places = new ArrayList<>();
        if (own != null) {
            if (source == TrendSource.AGRIVO) {
                add(places, AreaLevel.VILLAGE, own.villageId(), own.village());
                add(places, AreaLevel.SUB_DISTRICT, own.subDistrictId(), own.subDistrict());
            }
            add(places, AreaLevel.DISTRICT, own.districtId(), own.district());
            add(places, AreaLevel.STATE, own.stateId(), own.state());
        }
        places.add(new Place(AreaLevel.INDIA, null, null));
        return places;
    }

    private static void add(List<Place> places, AreaLevel level, UUID id, String name) {
        if (id != null) {
            places.add(new Place(level, id, name));
        }
    }

    private static BigDecimal acres(SownCrop crop) {
        return crop.acres().setScale(1, RoundingMode.HALF_UP);
    }

    private static DemandDTO demand(CropPrice price, BigDecimal share, BigDecimal before) {
        if (price == null) {
            var none = DemandRules.of(null, null, null, share, before);
            return new DemandDTO(none.level(), none.reasons(), null, null, null, null, null, null);
        }
        var demand = DemandRules.of(price.average(), price.change(), price.msp(), share, before);
        return new DemandDTO(demand.level(), demand.reasons(), price.commodityId(), price.average(), price.change(),
                price.changeDays(), price.msp(), price.lastDate());
    }
}
