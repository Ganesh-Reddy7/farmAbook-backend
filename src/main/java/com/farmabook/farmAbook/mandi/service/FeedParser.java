package com.farmabook.farmAbook.mandi.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/** Reads the rows of the data.gov.in answer. Rows that make no sense are left out. */
@Component
public class FeedParser {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Half a rupee per kilo. Some markets fill in 0.01, or the price of a kilo or a bunch. */
    private static final BigDecimal LOWEST_POSSIBLE = new BigDecimal("50");
    private static final BigDecimal HIGHEST_POSSIBLE = new BigDecimal("9999999999");

    public Optional<FeedPrice> parse(JsonNode row) {
        try {
            String state = text(row, "state", 150);
            String district = text(row, "district", 150);
            String market = text(row, "market", 150);
            String commodity = text(row, "commodity", 150);
            LocalDate date = LocalDate.parse(text(row, "arrival_date", 10), DAY);
            BigDecimal modal = price(row, "modal_price");
            BigDecimal min = price(row, "min_price");
            BigDecimal max = price(row, "max_price");
            if (state.isEmpty() || market.isEmpty() || commodity.isEmpty() || modal == null
                    || date.isAfter(LocalDate.now().plusDays(1))) {
                return Optional.empty();
            }
            // Some markets report only the modal price, or mix up lowest and highest
            BigDecimal low = min == null ? modal : max == null ? min : min.min(max);
            BigDecimal high = max == null ? modal : min == null ? max : max.max(min);
            return Optional.of(new FeedPrice(state, district, market, commodity,
                    text(row, "variety", 150), text(row, "grade", 100), date, low.min(modal), modal, high.max(modal)));
        } catch (DateTimeParseException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    private String text(JsonNode row, String field, int maxLength) {
        String text = row.path(field).asText("").strip().replaceAll("\\s+", " ");
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    private BigDecimal price(JsonNode row, String field) {
        String text = text(row, field, 30);
        if (text.isEmpty() || text.equalsIgnoreCase("NA") || text.equals("-")) {
            return null;
        }
        BigDecimal price = new BigDecimal(text.replace(",", "")).setScale(2, RoundingMode.HALF_UP);
        return price.compareTo(LOWEST_POSSIBLE) >= 0 && price.compareTo(HIGHEST_POSSIBLE) < 0 ? price : null;
    }
}
