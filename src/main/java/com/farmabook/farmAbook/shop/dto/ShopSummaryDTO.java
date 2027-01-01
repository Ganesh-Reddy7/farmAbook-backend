package com.farmabook.farmAbook.shop.dto;

/** @param toReview licences and reported products that wait for an admin, 0 for others */
public record ShopSummaryDTO(long ordersToDo, long enquiriesToAnswer, long openOrders, long unread, long toReview) {
}
