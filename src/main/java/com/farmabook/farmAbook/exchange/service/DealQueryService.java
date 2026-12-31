package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.exchange.dto.DealDTO;
import com.farmabook.farmAbook.exchange.dto.DealDetailDTO;
import com.farmabook.farmAbook.exchange.dto.ExchangeSummaryDTO;
import com.farmabook.farmAbook.exchange.dto.ReviewDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.entity.ExchangeEvent;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeEventRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeRatingRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeReportRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DealQueryService {

    private static final int PAGE = 20;

    private final ExchangeDealRepository dealRepository;
    private final ExchangeRatingRepository ratingRepository;
    private final ExchangeEventRepository eventRepository;
    private final ExchangeReportRepository reportRepository;
    private final ItemMapper mapper;
    private final ExchangeNotices notices;

    public DealQueryService(ExchangeDealRepository dealRepository, ExchangeRatingRepository ratingRepository,
                            ExchangeEventRepository eventRepository, ExchangeReportRepository reportRepository,
                            ItemMapper mapper, ExchangeNotices notices) {
        this.dealRepository = dealRepository;
        this.ratingRepository = ratingRepository;
        this.eventRepository = eventRepository;
        this.reportRepository = reportRepository;
        this.mapper = mapper;
        this.notices = notices;
    }

    /** The latest first. */
    @Transactional(readOnly = true)
    public PageDTO<DealDTO> getMine(UUID userId, DealSide side, List<DealStatus> status, int page) {
        List<DealStatus> wanted = status == null || status.isEmpty() ? List.of(DealStatus.values()) : status;
        Pageable pageable = PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "dealNo"));
        Page<ExchangeDeal> deals = side == DealSide.TAKER
                ? dealRepository.findByTakerIdAndStatusIn(userId, wanted, pageable)
                : dealRepository.findByItem_OwnerIdAndStatusIn(userId, wanted, pageable);
        Map<UUID, UUID> photos = mapper.firstPhotos(
                deals.getContent().stream().map(d -> d.getItem().getId()).distinct().toList());
        return PageDTO.of(deals, d -> toDTO(d, side, photos.get(d.getItem().getId())));
    }

    @Transactional(readOnly = true)
    public DealDetailDTO getDetail(UUID userId, UUID dealId) {
        ExchangeDeal deal = dealRepository.findById(dealId)
                .orElseThrow(() -> new ResourceNotFoundException("Deal not found"));
        DealSide side = DealService.sideOf(userId, deal);
        ExchangeItem item = deal.getItem();
        boolean owner = side == DealSide.OWNER;
        boolean showsPlace = owner || deal.getStatus().showsPhone();
        var rating = ratingRepository.findAverage(owner ? deal.getTakerId() : item.getOwnerId());
        List<ReviewDTO> reviews = ratingRepository.findByDealIdOrderByCreatedAt(dealId).stream().map(ReviewDTO::of).toList();
        return new DealDetailDTO(toDTO(deal, side, mapper.firstPhotos(List.of(item.getId())).get(item.getId())),
                ItemMapper.region(item.getPincode()),
                showsPlace ? item.getPincode().getPincode() : null, showsPlace ? item.getPlace() : null,
                item.getKind().getNeedsPapers(), deal.getNote(), deal.getReasonNote(),
                ItemService.stars(rating), rating.getCount(),
                reviews.stream().anyMatch(r -> r.byOwner() == owner), reviews, stepsOf(dealId));
    }

    /** Whether the user rented it and gave it back. */
    @Transactional(readOnly = true)
    public boolean isRentDoneFor(UUID takerId, UUID dealId) {
        return dealRepository.findById(dealId).filter(d -> d.isRent() && d.getTakerId().equals(takerId)
                && d.getStatus() == DealStatus.COMPLETED).isPresent();
    }

    /** Some steps are told to both sides, but shown once. */
    private List<DealDetailDTO.Step> stepsOf(UUID dealId) {
        List<DealDetailDTO.Step> steps = new ArrayList<>();
        for (ExchangeEvent e : eventRepository.findByDeal_IdOrderByCreatedAtAsc(dealId)) {
            if (e.getType().isStep() && steps.stream().noneMatch(s -> s.type() == e.getType())) {
                steps.add(new DealDetailDTO.Step(e.getType(), e.getCreatedAt()));
            }
        }
        return steps;
    }

    @Transactional(readOnly = true)
    public ExchangeSummaryDTO getSummary(UUID userId, boolean admin) {
        return new ExchangeSummaryDTO(
                dealRepository.countByItem_OwnerIdAndStatus(userId, DealStatus.REQUESTED),
                dealRepository.countByItem_OwnerIdAndStatus(userId, DealStatus.HANDED_OVER),
                dealRepository.countByTakerIdAndStatus(userId, DealStatus.HANDED_OVER),
                notices.countUnread(userId), admin ? reportRepository.countReportedItems() : 0);
    }

    private static DealDTO toDTO(ExchangeDeal d, DealSide side, UUID photoId) {
        ExchangeItem item = d.getItem();
        boolean owner = side == DealSide.OWNER;
        String phone = owner ? d.getTakerPhone() : d.getOwnerPhone();
        return new DealDTO(d.getId(), d.getDealNo(), side, d.getType(), item.getId(), item.getKind().getCode(),
                item.getTitle(), photoId, owner ? d.getTakerName() : item.getOwnerName(),
                d.getStatus().showsPhone() ? phone : null, d.getQuantity(), d.getFromDay(), d.getToDay(), d.getPrice(),
                d.getDeposit(), d.getAmount(), d.getFinalAmount(), d.getPaidAt(), d.getStatus(), d.getAnswerBy(),
                d.getCreatedAt());
    }
}
