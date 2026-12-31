package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.DealType;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ItemCalendarTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 20);

    private static ExchangeDeal rent(DealStatus status, int quantity, int from, int to) {
        ExchangeDeal deal = new ExchangeDeal();
        deal.setType(DealType.RENT);
        deal.setStatus(status);
        deal.setQuantity(quantity);
        deal.setFromDay(TODAY.plusDays(from));
        deal.setToDay(TODAY.plusDays(to));
        return deal;
    }

    private static ExchangeDeal sale(DealStatus status, int quantity) {
        ExchangeDeal deal = new ExchangeDeal();
        deal.setType(DealType.SALE);
        deal.setStatus(status);
        deal.setQuantity(quantity);
        return deal;
    }

    @Test
    void rentedPiecesAreGoneFromTheFirstToTheLastDay() {
        ItemCalendar calendar = new ItemCalendar(20, List.of(rent(DealStatus.ACCEPTED, 15, 2, 4)), TODAY);

        assertThat(List.of(1, 2, 4, 5)).extracting(d -> calendar.freeOn(TODAY.plusDays(d))).containsExactly(20, 5, 5, 20);
        assertThat(calendar.freeBetween(TODAY, TODAY.plusDays(2))).isEqualTo(5);
        assertThat(calendar.freeBetween(TODAY.plusDays(5), TODAY.plusDays(9))).isEqualTo(20);
    }

    @Test
    void twoRentsOnDifferentDaysDoNotAddUp() {
        ItemCalendar calendar = new ItemCalendar(10,
                List.of(rent(DealStatus.ACCEPTED, 6, 1, 2), rent(DealStatus.HANDED_OVER, 7, 3, 4)), TODAY);

        assertThat(calendar.freeBetween(TODAY, TODAY.plusDays(5))).isEqualTo(3);
    }

    @Test
    void onlyWhatTheOwnerAgreedToTakesPieces() {
        ItemCalendar calendar = new ItemCalendar(2, List.of(rent(DealStatus.REQUESTED, 1, 0, 1),
                rent(DealStatus.CANCELLED, 1, 0, 1), sale(DealStatus.COMPLETED, 1)), TODAY);

        assertThat(calendar.freeForSale()).isEqualTo(2);
    }

    @Test
    void aPromisedSaleTakesThePieceOnEveryDay() {
        ItemCalendar calendar = new ItemCalendar(2, List.of(sale(DealStatus.ACCEPTED, 1)), TODAY);

        assertThat(calendar.days()).hasSize(ItemCalendar.DAYS_AHEAD + 1).allMatch(day -> day.free() == 1);
    }

    @Test
    void whatIsRentedLaterCannotBeSold() {
        assertThat(new ItemCalendar(3, List.of(rent(DealStatus.ACCEPTED, 1, 40, 42)), TODAY).freeForSale()).isEqualTo(2);
    }

    @Test
    void whatIsLateIsStillNotThereToday() {
        ItemCalendar calendar = new ItemCalendar(1, List.of(rent(DealStatus.HANDED_OVER, 1, -5, -2)), TODAY);

        assertThat(calendar.freeOn(TODAY)).isZero();
        assertThat(calendar.freeOn(TODAY.plusDays(1))).isEqualTo(1);
    }
}
