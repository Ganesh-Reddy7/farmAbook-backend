package com.farmabook.farmAbook.mandi.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;
import com.farmabook.farmAbook.catalog.crop.repository.CropMspRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.mandi.dto.CommodityDetailDTO;
import com.farmabook.farmAbook.mandi.dto.CommodityPriceDTO;
import com.farmabook.farmAbook.mandi.dto.DayPriceDTO;
import com.farmabook.farmAbook.mandi.dto.MandiOverviewDTO;
import com.farmabook.farmAbook.mandi.dto.MarketPriceDTO;
import com.farmabook.farmAbook.mandi.dto.PriceChangesDTO;
import com.farmabook.farmAbook.mandi.entity.MandiCommodity;
import com.farmabook.farmAbook.mandi.entity.MandiFollow;
import com.farmabook.farmAbook.mandi.enums.PricePeriod;
import com.farmabook.farmAbook.mandi.repository.MandiCommodityRepository;
import com.farmabook.farmAbook.mandi.repository.MandiFollowRepository;
import com.farmabook.farmAbook.mandi.repository.MandiPriceRepository;
import com.farmabook.farmAbook.mandi.repository.MandiPriceRepository.CommodityFigures;

import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
public class MandiService {

    /** Not every market reports every day. */
    private static final int LATEST_DAYS = 7;
    /** A single market says little about a state, but there are seldom more in a district. */
    private static final int COMPARED_MARKETS = 3;

    private final MandiPriceRepository priceRepository;
    private final MandiCommodityRepository commodityRepository;
    private final MandiFollowRepository followRepository;
    private final CropMspRepository mspRepository;
    private final CropNameService cropNameService;

    public MandiService(MandiPriceRepository priceRepository, MandiCommodityRepository commodityRepository,
                        MandiFollowRepository followRepository, CropMspRepository mspRepository,
                        CropNameService cropNameService) {
        this.priceRepository = priceRepository;
        this.commodityRepository = commodityRepository;
        this.followRepository = followRepository;
        this.mspRepository = mspRepository;
        this.cropNameService = cropNameService;
    }

    /** Followed commodities first, then those sold in the most markets. */
    public MandiOverviewDTO getOverview(UUID userId, UUID stateId, UUID districtId) {
        priceRepository.planEachQuery();
        LocalDate last = priceRepository.findLastDate().orElse(null);
        if (last == null) {
            return new MandiOverviewDTO(null, List.of(), List.of());
        }
        Map<UUID, CommodityFigures> figures = figures(null, stateId, districtId, last, PricePeriod.DAY);
        Set<UUID> followed = followRepository.findCommodityIds(userId);
        Set<UUID> shown = new HashSet<>(figures.keySet());
        shown.addAll(followed);
        Map<Boolean, List<CommodityPriceDTO>> byPrice = toDTOs(shown, figures, followed)
                .sorted(Comparator.comparing(CommodityPriceDTO::followed).reversed()
                        .thenComparing(Comparator.comparingLong(CommodityPriceDTO::markets).reversed())
                        .thenComparing(CommodityPriceDTO::name))
                .collect(Collectors.partitioningBy(c -> c.average() != null));
        return new MandiOverviewDTO(last, byPrice.get(true), byPrice.get(false));
    }

    /** Commodities whose price rose or fell in the region, the largest change first. */
    public PriceChangesDTO getChanges(UUID userId, UUID stateId, UUID districtId, PricePeriod period) {
        priceRepository.planEachQuery();
        LocalDate last = priceRepository.findLastDate().orElse(null);
        if (last == null) {
            return new PriceChangesDTO(null, null, List.of());
        }
        LocalDate comparable = priceRepository.findFirstDate().plusDays(period.days());
        if (comparable.isAfter(last)) {
            return new PriceChangesDTO(last, comparable, List.of());
        }
        int enough = districtId == null ? COMPARED_MARKETS : 1;
        Map<UUID, CommodityFigures> figures = figures(null, stateId, districtId, last, period);
        figures.values().removeIf(f -> f.getCompared() < enough);
        List<CommodityPriceDTO> changes = toDTOs(figures.keySet(), figures, followRepository.findCommodityIds(userId))
                .filter(c -> c.changePercent() != null && c.changePercent().signum() != 0)
                .sorted(Comparator.comparing((CommodityPriceDTO c) -> c.changePercent().abs()).reversed()
                        .thenComparing(CommodityPriceDTO::name))
                .toList();
        return new PriceChangesDTO(last, null, changes);
    }

    private Map<UUID, CommodityFigures> figures(UUID commodityId, UUID stateId, UUID districtId, LocalDate last,
                                                PricePeriod period) {
        return priceRepository.findFigures(commodityId, stateId, districtId, last.minusDays(LATEST_DAYS - 1),
                        last.minusDays(period.oldestDays()), period.days()).stream()
                .collect(Collectors.toMap(CommodityFigures::getCommodityId, Function.identity()));
    }

    private Stream<CommodityPriceDTO> toDTOs(Set<UUID> commodityIds, Map<UUID, CommodityFigures> figures,
                                             Set<UUID> followed) {
        Map<UUID, List<UUID>> farmCrops = farmCropIds(commodityIds);
        return commodityRepository.findWithCropByIdIn(commodityIds).stream()
                .map(c -> toDTO(c, farmCrops.get(c.getId()), figures.get(c.getId()), followed.contains(c.getId())));
    }

    private Map<UUID, List<UUID>> farmCropIds(Set<UUID> commodityIds) {
        return commodityIds.isEmpty() ? Map.of() : commodityRepository.findFarmCrops(commodityIds).stream()
                .collect(Collectors.groupingBy(MandiCommodityRepository.FarmCrop::getCommodityId,
                        Collectors.mapping(MandiCommodityRepository.FarmCrop::getCropId, Collectors.toList())));
    }

    /** A commodity can be opened without prices in the region, to choose another one. */
    public CommodityDetailDTO getCommodity(UUID userId, UUID commodityId, UUID stateId, UUID districtId) {
        priceRepository.planEachQuery();
        MandiCommodity commodity = find(commodityId);
        LocalDate last = priceRepository.findLastDate().orElseGet(LocalDate::now);
        LocalDate since = last.minusDays(LATEST_DAYS - 1);
        LocalDate compareSince = last.minusDays(PricePeriod.DAY.oldestDays());
        CommodityFigures figures = figures(commodityId, stateId, districtId, last, PricePeriod.DAY).get(commodityId);
        Optional<CropMsp> msp = Optional.ofNullable(commodity.getCrop()).flatMap(crop -> mspRepository
                .findFirstByCrop_IdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(crop.getId(), LocalDate.now()));
        List<MarketPriceDTO> markets = priceRepository
                .findMarketPrices(commodityId, stateId, districtId, since, compareSince).stream()
                .map(p -> new MarketPriceDTO(p.getMarketId(), p.getMarket(), p.getDistrict(), p.getState(),
                        p.getVariety(), p.getGrade(), p.getPriceDate(), p.getLow(), p.getModal(), p.getHigh(),
                        p.getPrevious() == null ? null : p.getModal().subtract(p.getPrevious())))
                .toList();
        return new CommodityDetailDTO(
                toDTO(commodity, farmCropIds(Set.of(commodityId)).get(commodityId), figures,
                        followRepository.existsById(new MandiFollow.Key(userId, commodityId))),
                msp.map(CropMsp::getPrice).orElse(null), msp.map(CropMsp::getSeason).orElse(null), markets);
    }

    /** One value per day on which a market of the region reported. Without variety and grade over all of them. */
    public List<DayPriceDTO> getTrend(UUID commodityId, UUID marketId, UUID stateId, UUID districtId,
                                      String variety, String grade, int days) {
        priceRepository.planEachQuery();
        find(commodityId);
        return priceRepository.findTrend(commodityId, marketId, stateId, districtId, variety, grade,
                        LocalDate.now().minusDays(days)).stream()
                .map(d -> new DayPriceDTO(d.getDay(), d.getLow(), rupees(d.getAverage()), d.getHigh()))
                .toList();
    }

    @Transactional
    public void follow(UUID userId, UUID commodityId) {
        find(commodityId);
        followRepository.follow(userId, commodityId);
    }

    @Transactional
    public void unfollow(UUID userId, UUID commodityId) {
        followRepository.unfollow(userId, commodityId);
    }

    private MandiCommodity find(UUID commodityId) {
        return commodityRepository.findById(commodityId)
                .orElseThrow(() -> new ResourceNotFoundException("Commodity not found"));
    }

    private CommodityPriceDTO toDTO(MandiCommodity commodity, List<UUID> farmCropIds, CommodityFigures figures,
                                    boolean followed) {
        List<UUID> crops = farmCropIds == null ? List.of() : farmCropIds;
        UUID cropId = commodity.getCrop() == null ? null : commodity.getCrop().getId();
        return figures == null
                ? new CommodityPriceDTO(commodity.getId(), commodity.getName(), displayName(commodity), cropId,
                        crops, 0, null, null, null, null, null, 0, null, followed)
                : new CommodityPriceDTO(commodity.getId(), commodity.getName(), displayName(commodity), cropId,
                        crops, figures.getMarkets(), figures.getLowest(), rupees(figures.getAverage()), figures.getHighest(),
                        rupees(figures.getChange()), percent(figures), figures.getCompared(),
                        figures.getLastDate(), followed);
    }

    private BigDecimal percent(CommodityFigures figures) {
        BigDecimal before = figures.getPrevious();
        return before == null || before.signum() == 0 ? null : figures.getChange().multiply(BigDecimal.valueOf(100))
                .divide(before, 1, RoundingMode.HALF_UP);
    }

    private String displayName(MandiCommodity commodity) {
        String own = switch (LocaleContextHolder.getLocale().getLanguage()) {
            case "te" -> commodity.getNameTe();
            case "hi" -> commodity.getNameHi();
            default -> null;
        };
        return own != null || commodity.getCrop() == null ? own
                : cropNameService.displayName(commodity.getCrop(), null);
    }

    private BigDecimal rupees(BigDecimal amount) {
        return amount == null ? null : amount.setScale(0, RoundingMode.HALF_UP);
    }
}
