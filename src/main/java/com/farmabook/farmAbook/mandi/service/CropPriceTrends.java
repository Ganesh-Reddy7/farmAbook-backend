package com.farmabook.farmAbook.mandi.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.repository.CropMspRepository;
import com.farmabook.farmAbook.mandi.entity.MandiCommodity;
import com.farmabook.farmAbook.mandi.enums.PricePeriod;
import com.farmabook.farmAbook.mandi.repository.MandiCommodityRepository;
import com.farmabook.farmAbook.mandi.repository.MandiCommodityRepository.FarmCrop;
import com.farmabook.farmAbook.mandi.repository.MandiPriceRepository;
import com.farmabook.farmAbook.mandi.repository.MandiPriceRepository.CommodityFigures;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What sown crops cost in the mandis and how that changed, for other modules. */
@Service
public class CropPriceTrends {

    /**
     * @param average    rupees per quintal
     * @param change     in percent, or null when fewer than three markets have a price before
     * @param changeDays over how many days
     * @param msp        the support price now, or null
     */
    public record CropPrice(UUID commodityId, BigDecimal average, BigDecimal change, Integer changeDays,
                            BigDecimal msp, LocalDate lastDate) {
    }

    private final MandiPriceRepository prices;
    private final MandiCommodityRepository commodities;
    private final CropMspRepository mspRepository;
    private final CropMetaDataRepository crops;

    public CropPriceTrends(MandiPriceRepository prices, MandiCommodityRepository commodities,
                           CropMspRepository mspRepository, CropMetaDataRepository crops) {
        this.prices = prices;
        this.commodities = commodities;
        this.mspRepository = mspRepository;
        this.crops = crops;
    }

    /**
     * Prices of crops by their English names, as our list has some crops several times under the same name. In a state,
     * or in all of India without one. Crops without a recent price are missing. The
     * change is over a month, or over a week until there are prices of a month.
     */
    @Transactional(readOnly = true)
    public Map<String, CropPrice> find(Collection<String> cropNames, UUID stateId) {
        prices.planEachQuery();
        LocalDate last = prices.findLastDate().orElse(null);
        if (last == null || cropNames.isEmpty()) {
            return Map.of();
        }
        LocalDate first = prices.findFirstDate();
        PricePeriod period = first.plusDays(PricePeriod.MONTH.days()).isAfter(last) ? PricePeriod.WEEK : PricePeriod.MONTH;
        Map<UUID, CommodityFigures> figures = prices.findFigures(null, stateId, null,
                        last.minusDays(MandiService.LATEST_DAYS - 1), last.minusDays(period.oldestDays()), period.days())
                .stream().collect(Collectors.toMap(CommodityFigures::getCommodityId, Function.identity()));
        if (figures.isEmpty()) {
            return Map.of();
        }
        Map<UUID, MandiCommodity> known = commodities.findWithCropByIdIn(figures.keySet()).stream()
                .collect(Collectors.toMap(MandiCommodity::getId, Function.identity()));
        // Sold as the farmer harvests it first (not milled), then what most markets have
        Comparator<UUID> best = Comparator.comparing((UUID id) -> known.get(id).getCrop() != null)
                .thenComparing(id -> figures.get(id).getMarkets());
        List<FarmCrop> farmCrops = commodities.findFarmCrops(figures.keySet());
        Map<UUID, String> names = crops.findAllById(farmCrops.stream().map(FarmCrop::getCropId).distinct().toList())
                .stream().collect(Collectors.toMap(CropMetaData::getId, CropMetaData::getCropName));
        Map<String, List<UUID>> byCrop = farmCrops.stream()
                .filter(farm -> cropNames.contains(names.get(farm.getCropId())))
                .collect(Collectors.groupingBy(farm -> names.get(farm.getCropId()),
                        Collectors.mapping(FarmCrop::getCommodityId, Collectors.toList())));
        Map<String, CropPrice> found = new HashMap<>();
        byCrop.forEach((crop, sold) -> {
            MandiCommodity commodity = known.get(sold.stream().max(best).orElseThrow());
            found.put(crop, toPrice(commodity, figures.get(commodity.getId()), period));
        });
        return found;
    }

    private CropPrice toPrice(MandiCommodity commodity, CommodityFigures f, PricePeriod period) {
        boolean comparable = f.getCompared() >= MandiService.COMPARED_MARKETS && f.getPrevious().signum() > 0;
        BigDecimal msp = commodity.getCrop() == null ? null : mspRepository
                .findFirstByCrop_IdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        commodity.getCrop().getId(), LocalDate.now())
                .map(CropMsp::getPrice).orElse(null);
        return new CropPrice(commodity.getId(), f.getAverage().setScale(0, RoundingMode.HALF_UP),
                comparable ? f.getChange().multiply(BigDecimal.valueOf(100))
                        .divide(f.getPrevious(), 1, RoundingMode.HALF_UP) : null,
                comparable ? period.days() : null, msp, f.getLastDate());
    }
}
