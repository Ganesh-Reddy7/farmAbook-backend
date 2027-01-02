package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.livestock.dto.LivestockSummaryDTO;
import com.farmabook.farmAbook.livestock.dto.RequestDTO;
import com.farmabook.farmAbook.livestock.dto.RequestDetailDTO;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockEvent;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;
import com.farmabook.farmAbook.livestock.repository.LivestockEventRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockReportRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockRequestRepository;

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
public class RequestQueryService {

    private static final int PAGE = 20;

    private final LivestockRequestRepository requestRepository;
    private final LivestockEventRepository eventRepository;
    private final LivestockReportRepository reportRepository;
    private final LivestockMapper mapper;
    private final LivestockNotices notices;
    private final RatingService ratingService;

    public RequestQueryService(LivestockRequestRepository requestRepository, LivestockEventRepository eventRepository,
                               LivestockReportRepository reportRepository, LivestockMapper mapper,
                               LivestockNotices notices, RatingService ratingService) {
        this.requestRepository = requestRepository;
        this.eventRepository = eventRepository;
        this.reportRepository = reportRepository;
        this.mapper = mapper;
        this.notices = notices;
        this.ratingService = ratingService;
    }

    /** The latest first. */
    @Transactional(readOnly = true)
    public PageDTO<RequestDTO> getMine(UUID userId, RequestSide side, List<RequestStatus> status, int page) {
        List<RequestStatus> wanted = status == null || status.isEmpty() ? List.of(RequestStatus.values()) : status;
        Pageable pageable = PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "requestNo"));
        Page<LivestockRequest> requests = side == RequestSide.BUYER
                ? requestRepository.findByBuyerIdAndStatusIn(userId, wanted, pageable)
                : requestRepository.findByAnimal_OwnerIdAndStatusIn(userId, wanted, pageable);
        Map<UUID, UUID> photos = mapper.firstPhotos(
                requests.getContent().stream().map(q -> q.getAnimal().getId()).distinct().toList());
        return PageDTO.of(requests, q -> toDTO(q, side, photos.get(q.getAnimal().getId())));
    }

    @Transactional(readOnly = true)
    public RequestDetailDTO getDetail(UUID userId, UUID requestId) {
        LivestockRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        RequestSide side = RequestService.sideOf(userId, request);
        LivestockAnimal animal = request.getAnimal();
        boolean showsPlace = side == RequestSide.SELLER || request.getStatus().showsPhone();
        return new RequestDetailDTO(
                toDTO(request, side, mapper.firstPhotos(List.of(animal.getId())).get(animal.getId())),
                LivestockMapper.region(animal.getPincode()), showsPlace ? animal.getPincode().getPincode() : null,
                showsPlace ? animal.getPlace() : null, showsPlace ? animal.getEarTag() : null,
                animal.getKind().getRearingOnly(), request.getNote(), request.getReasonNote(),
                ratingService.ofRequest(side == RequestSide.SELLER ? request.getBuyerId() : animal.getOwnerId(), requestId),
                ratingService.isRated(requestId, side == RequestSide.SELLER), stepsOf(requestId));
    }

    /** For its cost in the investments. */
    @Transactional(readOnly = true)
    public boolean isBoughtBy(UUID buyerId, UUID requestId) {
        return requestRepository.findById(requestId)
                .filter(q -> q.getBuyerId().equals(buyerId) && q.getStatus() == RequestStatus.SOLD).isPresent();
    }

    /** Some steps are told to both sides, but shown once. */
    private List<RequestDetailDTO.Step> stepsOf(UUID requestId) {
        List<RequestDetailDTO.Step> steps = new ArrayList<>();
        for (LivestockEvent e : eventRepository.findByRequest_IdOrderByCreatedAtAsc(requestId)) {
            if (e.getType() != LivestockEventType.RATED && steps.stream().noneMatch(s -> s.type() == e.getType())) {
                steps.add(new RequestDetailDTO.Step(e.getType(), e.getCreatedAt()));
            }
        }
        return steps;
    }

    @Transactional(readOnly = true)
    public LivestockSummaryDTO getSummary(UUID userId, boolean admin) {
        long toAnswer = requestRepository.countByAnimal_OwnerIdAndStatusAndBySeller(userId, RequestStatus.REQUESTED, false)
                + requestRepository.countByBuyerIdAndStatusAndBySeller(userId, RequestStatus.REQUESTED, true);
        return new LivestockSummaryDTO(toAnswer, requestRepository.countAccepted(userId), notices.countUnread(userId),
                admin ? reportRepository.countReported() : 0);
    }

    private static RequestDTO toDTO(LivestockRequest q, RequestSide side, UUID photoId) {
        LivestockAnimal animal = q.getAnimal();
        boolean seller = side == RequestSide.SELLER;
        String phone = seller ? q.getBuyerPhone() : q.getSellerPhone();
        return new RequestDTO(q.getId(), q.getRequestNo(), side,
                q.getStatus() == RequestStatus.REQUESTED && q.answeredBy() == side, q.getBySeller(), animal.getId(),
                animal.getKind().getCode(), animal.getKind().getName().text(), LivestockMapper.breedName(animal), photoId,
                seller ? q.getBuyerName() : animal.getOwnerName(), q.getStatus().showsPhone() ? phone : null,
                q.getQuantity(), q.getAmount(), q.getFinalAmount(), q.getStatus(), q.getAnswerBy(), q.getCreatedAt());
    }
}
