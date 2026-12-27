package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.dto.ListingDTO;
import com.farmabook.farmAbook.market.dto.OrderLineDTO;
import com.farmabook.farmAbook.market.dto.OrderRequestDTO;
import com.farmabook.farmAbook.market.dto.QuoteDTO;
import com.farmabook.farmAbook.market.dto.QuoteLineDTO;
import com.farmabook.farmAbook.market.dto.QuoteRequestDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketOffer;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketOrderItem;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Turns a wish into an order: finds the farmers, checks prices and reserves the crop. */
@Service
public class OrderPlacementService {

    static final Duration TIME_TO_CONFIRM = Duration.ofHours(48);
    static final Duration TIME_TO_PAY = Duration.ofHours(48);
    private static final int MAX_FARMERS = 50;

    private final MarketListingRepository listingRepository;
    private final MarketOrderRepository orderRepository;
    private final MarketProfileService profileService;
    private final PriceSuggestionService priceSuggestionService;
    private final MarketNotificationService notifications;
    private final ListingMapper mapper;

    public OrderPlacementService(MarketListingRepository listingRepository, MarketOrderRepository orderRepository,
                                 MarketProfileService profileService, PriceSuggestionService priceSuggestionService,
                                 MarketNotificationService notifications, ListingMapper mapper) {
        this.listingRepository = listingRepository;
        this.orderRepository = orderRepository;
        this.profileService = profileService;
        this.priceSuggestionService = priceSuggestionService;
        this.notifications = notifications;
        this.mapper = mapper;
    }

    /** Fills the wanted quantity from the cheapest listings of a region. Reserves nothing. */
    @Transactional(readOnly = true)
    public QuoteDTO quote(UUID userId, QuoteRequestDTO dto) {
        List<MarketListing> listings = listingRepository.findForQuote(dto.cropId(), dto.stateId(),
                dto.districtId() == null, dto.districtId() == null ? dto.stateId() : dto.districtId(),
                ListingService.atLeast(dto.minGrade()), userId, PageRequest.of(0, MAX_FARMERS));
        BigDecimal missing = dto.quantity();
        List<MarketListing> chosen = new ArrayList<>();
        List<BigDecimal> parts = new ArrayList<>();
        for (MarketListing listing : listings) {
            BigDecimal part = missing.min(listing.getQuantity());
            if (part.signum() <= 0) break;
            // Too little for this farmer, but another one may take it
            if (part.compareTo(listing.smallestOrder()) < 0) continue;
            chosen.add(listing);
            parts.add(part);
            missing = missing.subtract(part);
        }
        List<ListingDTO> dtos = mapper.toDTOs(chosen);
        List<QuoteLineDTO> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < chosen.size(); i++) {
            BigDecimal amount = amountOf(parts.get(i), chosen.get(i).getPrice());
            lines.add(new QuoteLineDTO(dtos.get(i), parts.get(i), amount));
            total = total.add(amount);
        }
        BigDecimal quantity = dto.quantity().subtract(missing);
        return new QuoteDTO(lines, quantity, missing, total,
                quantity.signum() == 0 ? null : total.divide(quantity, 0, RoundingMode.HALF_UP),
                priceSuggestionService.suggest(dto.cropId(), dto.stateId()));
    }

    @Transactional
    public UUID place(UUID userId, OrderRequestDTO dto) {
        MarketProfile buyer = profileService.requireVerifiedBuyer(userId);
        Map<UUID, OrderLineDTO> lines = new HashMap<>();
        for (OrderLineDTO line : dto.lines()) {
            if (lines.put(line.listingId(), line) != null) {
                throw new BusinessRuleException("A listing can be ordered only once per order");
            }
        }
        List<MarketListing> listings = listingRepository.lockAll(lines.keySet());
        if (listings.size() != lines.size()) {
            throw new ResourceNotFoundException("Listing not found");
        }
        MarketListing first = listings.get(0);
        MarketOrder order = newOrder(buyer, first, FullAddress.require(dto.deliveryAddress()));
        for (MarketListing listing : listings) {
            OrderLineDTO line = lines.get(listing.getId());
            // One transport collects the order
            if (!listing.getCrop().getId().equals(first.getCrop().getId())
                    || !listing.getState().getId().equals(first.getState().getId())) {
                throw new BusinessRuleException("An order can only have one crop from one state");
            }
            checkCanBuy(listing, userId, line.quantity());
            if (listing.getPrice().compareTo(line.price()) != 0) {
                throw new BusinessRuleException("A price has changed. Please check the order again");
            }
            reserve(order, listing, line.quantity(), listing.getPrice(), OrderItemStatus.PENDING);
        }
        order.updateTotal();
        order.moveTo(OrderStatus.AWAITING_FARMERS, LocalDateTime.now().plus(TIME_TO_CONFIRM));
        orderRepository.save(order);
        for (MarketOrderItem item : order.getItems()) {
            notifications.aboutOrder(item.getSeller().getUserId(), NotificationType.ORDER_RECEIVED, order,
                    buyer.getDisplayName(), item.getAmount());
        }
        return order.getId();
    }

    /** Both sides have agreed, so the farmer does not have to confirm again. */
    @Transactional
    public MarketOrder placeFromOffer(MarketOffer offer) {
        MarketProfile buyer = profileService.requireVerifiedBuyer(offer.getBuyer().getUserId());
        MarketListing listing = listingRepository.lockAll(List.of(offer.getListing().getId())).get(0);
        checkCanBuy(listing, buyer.getUserId(), offer.getQuantity());
        MarketOrder order = newOrder(buyer, listing, buyer.getAddress());
        reserve(order, listing, offer.getQuantity(), offer.agreedPrice(), OrderItemStatus.ACCEPTED);
        order.updateTotal();
        order.moveTo(OrderStatus.AWAITING_PAYMENT, LocalDateTime.now().plus(TIME_TO_PAY));
        return orderRepository.save(order);
    }

    static void checkCanBuy(MarketListing listing, UUID buyerId, BigDecimal quantity) {
        if (listing.getSeller().getUserId().equals(buyerId)) {
            throw new BusinessRuleException("You cannot buy your own crop");
        }
        if (!listing.isOnSale()) {
            throw new BusinessRuleException("This crop is no longer on sale");
        }
        if (quantity.compareTo(listing.getQuantity()) > 0) {
            throw new BusinessRuleException("Less is left than you want to buy");
        }
        if (quantity.compareTo(listing.smallestOrder()) < 0) {
            throw new BusinessRuleException("The farmer does not sell such a small quantity");
        }
    }

    private MarketOrder newOrder(MarketProfile buyer, MarketListing listing, String address) {
        MarketOrder order = new MarketOrder();
        order.setBuyer(buyer);
        order.setCrop(listing.getCrop());
        order.setState(listing.getState());
        order.setDeliveryAddress(address);
        return order;
    }

    private void reserve(MarketOrder order, MarketListing listing, BigDecimal quantity, BigDecimal price,
                         OrderItemStatus status) {
        listing.setQuantity(listing.getQuantity().subtract(quantity));
        MarketOrderItem item = new MarketOrderItem();
        item.setOrder(order);
        item.setListing(listing);
        item.setSeller(listing.getSeller());
        item.setQuantity(quantity);
        item.setPrice(price);
        item.setAmount(amountOf(quantity, price));
        item.setVariety(listing.getVariety());
        item.setGrade(listing.getGrade());
        item.setStatus(status);
        order.getItems().add(item);
    }

    private static BigDecimal amountOf(BigDecimal quantity, BigDecimal price) {
        return quantity.multiply(price).setScale(2, RoundingMode.HALF_UP);
    }
}
