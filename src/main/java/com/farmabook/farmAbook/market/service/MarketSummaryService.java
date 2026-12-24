package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.market.dto.MarketSummaryDTO;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;
import com.farmabook.farmAbook.market.repository.MarketNotificationRepository;
import com.farmabook.farmAbook.market.repository.MarketOfferRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;
import com.farmabook.farmAbook.market.repository.MarketPayoutRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class MarketSummaryService {

    private final MarketListingRepository listingRepository;
    private final MarketOfferRepository offerRepository;
    private final MarketOrderRepository orderRepository;
    private final MarketPayoutRepository payoutRepository;
    private final MarketNotificationRepository notificationRepository;

    public MarketSummaryService(MarketListingRepository listingRepository, MarketOfferRepository offerRepository,
                                MarketOrderRepository orderRepository, MarketPayoutRepository payoutRepository,
                                MarketNotificationRepository notificationRepository) {
        this.listingRepository = listingRepository;
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.payoutRepository = payoutRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public MarketSummaryDTO getMine(UUID userId) {
        return new MarketSummaryDTO(
                listingRepository.countOnSale(userId),
                offerRepository.countToAnswer(userId, LocalDateTime.now()),
                orderRepository.countToDo(userId),
                payoutRepository.sumDue(userId),
                notificationRepository.countByUserIdAndIsReadFalse(userId));
    }
}
