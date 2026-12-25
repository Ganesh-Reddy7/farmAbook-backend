package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.repository.MarketOfferRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Closes offers and orders nobody acted on, so that the crop goes back on sale. */
@Slf4j
@Component
public class MarketExpiryJob {

    private final MarketOfferRepository offerRepository;
    private final MarketOrderRepository orderRepository;
    private final OrderFlowService orderFlowService;

    public MarketExpiryJob(MarketOfferRepository offerRepository, MarketOrderRepository orderRepository,
                           OrderFlowService orderFlowService) {
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.orderFlowService = orderFlowService;
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT15M")
    @Transactional
    public void expireOffers() {
        offerRepository.expire(LocalDateTime.now());
    }

    /** One transaction per order, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT15M")
    public void expireOrders() {
        for (UUID orderId : orderRepository.findOverdue(
                List.of(OrderStatus.AWAITING_FARMERS, OrderStatus.AWAITING_PAYMENT), LocalDateTime.now())) {
            try {
                orderFlowService.expire(orderId);
            } catch (RuntimeException e) {
                log.error("Could not expire market order {}", orderId, e);
            }
        }
    }
}
