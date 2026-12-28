package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PersonDTO;
import com.farmabook.farmAbook.market.dto.SampleDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.entity.MarketSample;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.SampleStatus;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.repository.MarketSampleRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;

/** Buyers can ask for a sample before they order a large quantity. */
@Service
public class SampleService {

    private final MarketSampleRepository sampleRepository;
    private final ListingService listingService;
    private final MarketProfileService profileService;
    private final MarketNotificationService notifications;
    private final ListingMapper mapper;

    public SampleService(MarketSampleRepository sampleRepository, ListingService listingService,
                         MarketProfileService profileService, MarketNotificationService notifications,
                         ListingMapper mapper) {
        this.sampleRepository = sampleRepository;
        this.listingService = listingService;
        this.profileService = profileService;
        this.notifications = notifications;
        this.mapper = mapper;
    }

    @Transactional
    public void request(UUID userId, UUID listingId) {
        MarketProfile buyer = profileService.requireVerifiedBuyer(userId);
        MarketListing listing = listingService.require(listingId);
        OrderPlacementService.checkCanBuy(listing, userId, listing.smallestOrder());
        if (sampleRepository.existsByListing_IdAndBuyer_UserIdAndStatus(listingId, userId, SampleStatus.REQUESTED)) {
            throw new BusinessRuleException("You already asked for a sample");
        }
        MarketSample sample = new MarketSample();
        sample.setListing(listing);
        sample.setBuyer(buyer);
        sample.setAddress(FullAddress.require(buyer.getAddress()));
        sampleRepository.save(sample);
        notifications.aboutListing(listing.getSeller().getUserId(), NotificationType.SAMPLE_REQUESTED, listing,
                buyer.getDisplayName(), null);
    }

    @Transactional
    public void answer(UUID userId, UUID sampleId, boolean sent) {
        MarketSample sample = sampleRepository.findById(sampleId)
                .orElseThrow(() -> new ResourceNotFoundException("Sample request not found"));
        MarketProfile seller = sample.getListing().getSeller();
        if (!seller.getUserId().equals(userId)) {
            throw new AccessDeniedException("This request belongs to someone else");
        }
        if (sample.getStatus() != SampleStatus.REQUESTED) {
            throw new BusinessRuleException("This request is already answered");
        }
        sample.setAddress(currentAddress(sample));
        sample.setStatus(sent ? SampleStatus.SENT : SampleStatus.DECLINED);
        notifications.aboutListing(sample.getBuyer().getUserId(),
                sent ? NotificationType.SAMPLE_SENT : NotificationType.SAMPLE_DECLINED, sample.getListing(),
                seller.getDisplayName(), null);
    }

    @Transactional(readOnly = true)
    public PageDTO<SampleDTO> getMine(UUID userId, TradeSide side, List<SampleStatus> status, int page) {
        Pageable pageable = PageRequest.of(page, 20);
        List<SampleStatus> wanted = EnumFilter.orAll(status, SampleStatus.class);
        boolean selling = side == TradeSide.SELLING;
        return PageDTO.of(selling
                ? sampleRepository.findByListing_Seller_UserIdAndStatusInOrderByCreatedAtDesc(userId, wanted, pageable)
                : sampleRepository.findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(userId, wanted, pageable),
                s -> toDTO(s, selling));
    }

    /** Until the farmer has answered, a corrected address of the buyer counts. */
    private static String currentAddress(MarketSample sample) {
        String latest = sample.getBuyer().getAddress();
        return sample.getStatus() == SampleStatus.REQUESTED && latest != null ? latest : sample.getAddress();
    }

    /** The farmer keeps the contact after sending, to ask whether the sample arrived. */
    private SampleDTO toDTO(MarketSample sample, boolean selling) {
        MarketProfile buyer = sample.getBuyer();
        boolean contact = selling && sample.getStatus() != SampleStatus.DECLINED;
        return new SampleDTO(sample.getId(), mapper.toDTO(sample.getListing(), null), PersonDTO.of(buyer),
                contact ? currentAddress(sample) : null,
                contact ? profileService.phoneOf(buyer) : null,
                contact ? buyer.getBuyerType() : null,
                contact && buyer.getDistrict() != null ? buyer.getDistrict().getNameEn() : null,
                contact && buyer.getState() != null ? buyer.getState().getNameEn() : null,
                sample.getStatus(), sample.getCreatedAt());
    }
}
