package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.mandi.dto.CommodityPriceDTO;
import com.farmabook.farmAbook.mandi.service.MandiService;
import com.farmabook.farmAbook.market.dto.MarketSummaryDTO;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.service.MarketSummaryService;
import com.farmabook.farmAbook.market.service.OrderQueryService;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Mandi prices and the farmer's own orders in the E-Market. */
@Component
class TradeAnswers {

    private static final int MAX_PRICES = 8;
    private static final int MAX_ORDERS = 5;

    private final MandiService mandi;
    private final MarketSummaryService marketSummary;
    private final OrderQueryService orders;
    private final QuestionReader reader;

    TradeAnswers(MandiService mandi, MarketSummaryService marketSummary, OrderQueryService orders,
                 QuestionReader reader) {
        this.mandi = mandi;
        this.marketSummary = marketSummary;
        this.orders = orders;
        this.reader = reader;
    }

    /**
     * Prices of the farmer's state, or of the country when the state has none.
     *
     * @param named crops the question names. Without any the prices are of {@code own} and of the favorites
     */
    AnswerDTO prices(UUID userId, State state, String question, Set<UUID> named, Set<UUID> own) {
        if (state != null) {
            List<AnswerRowDTO> rows = rows(userId, state.getId(), question, named, own);
            if (!rows.isEmpty()) {
                return AnswerDTO.builder().topic(Topic.MANDI_PRICE).place(state.getNameEn()).rows(rows).build();
            }
        }
        return AnswerDTO.builder().topic(Topic.MANDI_PRICE).rows(rows(userId, null, question, named, own)).build();
    }

    private List<AnswerRowDTO> rows(UUID userId, UUID stateId, String question, Set<UUID> named, Set<UUID> own) {
        List<CommodityPriceDTO> all = mandi.getOverview(userId, stateId, null).commodities();
        List<CommodityPriceDTO> asked = all.stream().filter(c -> isOf(c, named) || isNamed(question, c)).toList();
        if (asked.isEmpty() && named.isEmpty()) {
            asked = all.stream().filter(c -> c.followed() || isOf(c, own)).toList();
        }
        return asked.stream().limit(MAX_PRICES).map(c -> AnswerRowDTO.builder()
                .cropName(crop(c.name())).cropDisplayName(c.displayName()).name(variety(c.name())).date(c.lastDate()).markets(c.markets())
                .lowest(c.lowest()).amount(c.average()).highest(c.highest()).change(c.change()).build()).toList();
    }

    private boolean isOf(CommodityPriceDTO c, Set<UUID> crops) {
        return c.cropId() != null && crops.contains(c.cropId()) || c.farmCropIds().stream().anyMatch(crops::contains);
    }

    /** "Paddy(Dhan)(Common)" is asked for as paddy. */
    private boolean isNamed(String question, CommodityPriceDTO c) {
        return reader.hasWord(question, Stream.of(c.name(), c.displayName()).filter(n -> n != null)
                .map(TradeAnswers::crop).toList());
    }

    private static String crop(String name) {
        return name.split("\\(")[0].trim();
    }

    /** "Common" for "Paddy(Common)", because the local name of all kinds is the same. */
    private static String variety(String name) {
        int at = name.indexOf('(');
        return at < 0 ? null : name.substring(at + 1).replace(")(", ", ").replace(")", "").trim();
    }

    AnswerDTO market(UUID userId) {
        MarketSummaryDTO open = marketSummary.getMine(userId);
        return AnswerDTO.builder().topic(Topic.MARKET).onSale(open.onSale()).offersToAnswer(open.offersToAnswer())
                .ordersToDo(open.ordersToDo()).moneyComing(open.moneyComing())
                .rows(orders.getMine(userId, TradeSide.SELLING, null, 0).items().stream().limit(MAX_ORDERS)
                        .map(o -> AnswerRowDTO.builder().cropName(o.cropName()).cropDisplayName(o.cropDisplayName())
                                .name(o.buyer() == null ? null : o.buyer().name()).quantity(o.quantity())
                                .amount(o.amount()).orderStatus(o.status()).date(o.createdAt().toLocalDate()).build())
                        .toList()).build();
    }
}
