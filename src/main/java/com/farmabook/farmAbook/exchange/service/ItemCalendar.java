package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.exchange.dto.FreeDayDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.enums.DealStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** How many pieces of an item are free. Only what the owner agreed to takes pieces, requests do not. */
public class ItemCalendar {

    static final int DAYS_AHEAD = 120;
    static final int LONGEST_RENT = 90;

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final int quantity;
    private final List<ExchangeDeal> deals;
    private final LocalDate today;

    /** @param deals of this item, others than those in DealStatus.TAKING are left out */
    ItemCalendar(int quantity, List<ExchangeDeal> deals, LocalDate today) {
        this.quantity = quantity;
        this.deals = deals.stream().filter(d -> DealStatus.TAKING.contains(d.getStatus())).toList();
        this.today = today;
    }

    public static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    static LocalDateTime now() {
        return LocalDateTime.now(INDIA);
    }

    LocalDate lastDay() {
        return today.plusDays(DAYS_AHEAD);
    }

    int freeOn(LocalDate day) {
        return quantity - deals.stream().filter(d -> takes(d, day)).mapToInt(ExchangeDeal::getQuantity).sum();
    }

    /** What is free on every one of these days. */
    int freeBetween(LocalDate from, LocalDate to) {
        return from.datesUntil(to.plusDays(1)).mapToInt(this::freeOn).min().orElse(0);
    }

    /** A sold piece is gone for good, so it must not be rented on any later day. */
    int freeForSale() {
        return freeBetween(today, lastDay());
    }

    List<FreeDayDTO> days() {
        return today.datesUntil(lastDay().plusDays(1)).map(day -> new FreeDayDTO(day, Math.max(0, freeOn(day)))).toList();
    }

    /** What is late still is not there today. */
    private boolean takes(ExchangeDeal deal, LocalDate day) {
        if (!deal.isRent()) return true;
        LocalDate back = deal.getStatus() == DealStatus.HANDED_OVER && deal.getToDay().isBefore(today)
                ? today : deal.getToDay();
        return !day.isBefore(deal.getFromDay()) && !day.isAfter(back);
    }
}
