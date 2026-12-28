package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.dto.OfferDTO;
import com.farmabook.farmAbook.market.dto.OfferRequestDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PersonDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketOffer;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.OfferStatus;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.repository.MarketOfferRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Buyers name their own price, farmers accept, refuse or name another one. */
@Service
public class OfferService {

    static final Duration TIME_TO_ANSWER = Duration.ofHours(48);

    private final MarketOfferRepository offerRepository;
    private final ListingService listingService;
    private final MarketProfileService profileService;
    private final OrderPlacementService placementService;
    private final MarketNotificationService notifications;
    private final ListingMapper mapper;

    public OfferService(MarketOfferRepository offerRepository, ListingService listingService,
                        MarketProfileService profileService, OrderPlacementService placementService,
                        MarketNotificationService notifications, ListingMapper mapper) {
        this.offerRepository = offerRepository;
        this.listingService = listingService;
        this.profileService = profileService;
        this.placementService = placementService;
        this.notifications = notifications;
        this.mapper = mapper;
    }

    @Transactional
    public OfferDTO create(UUID userId, UUID listingId, OfferRequestDTO dto) {
        MarketProfile buyer = profileService.requireVerifiedBuyer(userId);
        MarketListing listing = listingService.require(listingId);
        if (!listing.getNegotiable()) {
            throw new BusinessRuleException("The price of this listing is fixed");
        }
        OrderPlacementService.checkCanBuy(listing, userId, dto.quantity());
        if (offerRepository.existsByListing_IdAndBuyer_UserIdAndStatusIn(listingId, userId,
                List.of(OfferStatus.PENDING, OfferStatus.COUNTERED))) {
            throw new BusinessRuleException("You already have an open offer for this listing");
        }
        // An accepted offer becomes an order to this address
        FullAddress.require(buyer.getAddress());
        MarketOffer offer = new MarketOffer();
        offer.setListing(listing);
        offer.setBuyer(buyer);
        offer.setQuantity(dto.quantity());
        offer.setPrice(dto.price());
        offer.setMessage(dto.message() == null || dto.message().isBlank() ? null : dto.message().trim());
        offer.setExpiresAt(LocalDateTime.now().plus(TIME_TO_ANSWER));
        offerRepository.save(offer);
        notifications.aboutListing(listing.getSeller().getUserId(), NotificationType.OFFER_RECEIVED, listing,
                buyer.getDisplayName(), offer.getPrice());
        return toDTO(offer);
    }

    @Transactional(readOnly = true)
    public PageDTO<OfferDTO> getMine(UUID userId, TradeSide side, List<OfferStatus> status, int page) {
        Pageable pageable = PageRequest.of(page, 20);
        List<OfferStatus> wanted = EnumFilter.orAll(status, OfferStatus.class);
        return PageDTO.of(side == TradeSide.BUYING
                ? offerRepository.findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(userId, wanted, pageable)
                : offerRepository.findByListing_Seller_UserIdAndStatusInOrderByCreatedAtDesc(userId, wanted, pageable), this::toDTO);
    }

    /** Accepts the last price named by the other side and turns the offer into an order. Returns the order's id. */
    @Transactional
    public UUID accept(UUID userId, UUID offerId) {
        MarketOffer offer = lockForAnswer(userId, offerId);
        MarketOrder order = placementService.placeFromOffer(offer);
        offer.setStatus(OfferStatus.ACCEPTED);
        MarketProfile seller = offer.getListing().getSeller();
        boolean bySeller = seller.getUserId().equals(userId);
        MarketProfile other = bySeller ? offer.getBuyer() : seller;
        notifications.aboutOrder(other.getUserId(), NotificationType.OFFER_ACCEPTED, order,
                (bySeller ? seller : offer.getBuyer()).getDisplayName(), order.getTotal());
        return order.getId();
    }

    @Transactional
    public void reject(UUID userId, UUID offerId) {
        MarketOffer offer = lockForAnswer(userId, offerId);
        offer.setStatus(OfferStatus.REJECTED);
        boolean bySeller = offer.getListing().getSeller().getUserId().equals(userId);
        MarketProfile me = bySeller ? offer.getListing().getSeller() : offer.getBuyer();
        MarketProfile other = bySeller ? offer.getBuyer() : offer.getListing().getSeller();
        notifications.aboutListing(other.getUserId(), NotificationType.OFFER_REJECTED, offer.getListing(),
                me.getDisplayName(), offer.agreedPrice());
    }

    @Transactional
    public void counter(UUID userId, UUID offerId, BigDecimal price) {
        MarketOffer offer = lockForAnswer(userId, offerId);
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new BusinessRuleException("This offer is already answered");
        }
        offer.setCounterPrice(price);
        offer.setStatus(OfferStatus.COUNTERED);
        offer.setExpiresAt(LocalDateTime.now().plus(TIME_TO_ANSWER));
        notifications.aboutListing(offer.getBuyer().getUserId(), NotificationType.OFFER_COUNTERED, offer.getListing(),
                offer.getListing().getSeller().getDisplayName(), price);
    }

    @Transactional
    public void withdraw(UUID userId, UUID offerId) {
        MarketOffer offer = lock(offerId);
        if (!offer.getBuyer().getUserId().equals(userId)) {
            throw new AccessDeniedException("This offer belongs to someone else");
        }
        checkOpen(offer);
        offer.setStatus(OfferStatus.WITHDRAWN);
    }

    private MarketOffer lock(UUID offerId) {
        return offerRepository.lock(offerId).orElseThrow(() -> new ResourceNotFoundException("Offer not found"));
    }

    /** The farmer answers a new offer, the buyer a counter offer. */
    private MarketOffer lockForAnswer(UUID userId, UUID offerId) {
        MarketOffer offer = lock(offerId);
        UUID seller = offer.getListing().getSeller().getUserId();
        UUID buyer = offer.getBuyer().getUserId();
        if (!userId.equals(seller) && !userId.equals(buyer)) {
            throw new AccessDeniedException("This offer belongs to someone else");
        }
        checkOpen(offer);
        if (!userId.equals(offer.getStatus() == OfferStatus.PENDING ? seller : buyer)) {
            throw new BusinessRuleException("Please wait for the answer of the other side");
        }
        return offer;
    }

    private void checkOpen(MarketOffer offer) {
        if (!offer.getStatus().isOpen()) {
            throw new BusinessRuleException("This offer is already answered");
        }
        if (offer.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessRuleException("This offer has expired");
        }
    }

    private OfferDTO toDTO(MarketOffer o) {
        // Not marked in the table until the next clean-up
        OfferStatus status = o.getStatus().isOpen() && o.getExpiresAt().isBefore(LocalDateTime.now())
                ? OfferStatus.EXPIRED : o.getStatus();
        return new OfferDTO(o.getId(), mapper.toDTO(o.getListing(), null), PersonDTO.of(o.getBuyer()), o.getQuantity(),
                o.getPrice(), o.getCounterPrice(), o.getMessage(), status, o.getExpiresAt(), o.getCreatedAt());
    }
}
