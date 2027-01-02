package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.livestock.dto.ListingDecisionDTO;
import com.farmabook.farmAbook.livestock.dto.ListingReviewDTO;
import com.farmabook.farmAbook.livestock.dto.PhotoDataDTO;
import com.farmabook.farmAbook.livestock.entity.Listing;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockReport;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.ListingDecision;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.repository.LivestockAnimalRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockPhotoRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockReportRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockWantedRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Listings appear without a check, so admins look at what users report. */
@Service
public class LivestockAdminService {

    private static final int PAGE = 20;
    private static final String CHANGED = "This listing has changed in the meantime";

    private final LivestockAnimalRepository animalRepository;
    private final LivestockWantedRepository wantedRepository;
    private final LivestockPhotoRepository photoRepository;
    private final LivestockReportRepository reportRepository;
    private final UserRepository userRepository;
    private final LivestockLock lock;
    private final LivestockNotices notices;
    private final ListingRules rules;
    private final RequestService requestService;

    public LivestockAdminService(LivestockAnimalRepository animalRepository, LivestockWantedRepository wantedRepository,
                                 LivestockPhotoRepository photoRepository, LivestockReportRepository reportRepository,
                                 UserRepository userRepository, LivestockLock lock, LivestockNotices notices,
                                 ListingRules rules, RequestService requestService) {
        this.animalRepository = animalRepository;
        this.wantedRepository = wantedRepository;
        this.photoRepository = photoRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.lock = lock;
        this.notices = notices;
        this.rules = rules;
        this.requestService = requestService;
    }

    /** @param removed those that were removed, otherwise those with new reports */
    @Transactional(readOnly = true)
    public PageDTO<ListingReviewDTO> getAnimals(boolean removed, int page) {
        Pageable pageable = PageRequest.of(page, PAGE);
        Page<LivestockAnimal> animals = removed
                ? animalRepository.findByStatusOrderByUpdatedAtDesc(ListingStatus.REMOVED, pageable)
                : animalRepository.findReported(pageable);
        List<UUID> ids = animals.getContent().stream().map(LivestockAnimal::getId).toList();
        Map<UUID, List<UUID>> photos = ids.isEmpty() ? Map.of() : photoRepository.findInfo(ids).stream()
                .collect(Collectors.groupingBy(LivestockPhotoRepository.Info::getAnimalId,
                        Collectors.mapping(LivestockPhotoRepository.Info::getId, Collectors.toList())));
        Map<UUID, List<ListingReviewDTO.Report>> reports = byListing(
                reportRepository.findByAnimalIdInAndIsHandledFalseOrderByCreatedAt(ids), LivestockReport::getAnimalId);
        return PageDTO.of(animals, a -> new ListingReviewDTO(LivestockMapper.toDTO(a, null, null, 0), null,
                a.getDescription(), a.getHealthNote(), photos.getOrDefault(a.getId(), List.of()), a.getOwnerName(),
                phoneOf(a), a.getStatusNote(), reports.getOrDefault(a.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public PageDTO<ListingReviewDTO> getWanted(boolean removed, int page) {
        Pageable pageable = PageRequest.of(page, PAGE);
        Page<LivestockWanted> posts = removed
                ? wantedRepository.findByStatusOrderByUpdatedAtDesc(ListingStatus.REMOVED, pageable)
                : wantedRepository.findReported(pageable);
        Map<UUID, List<ListingReviewDTO.Report>> reports = byListing(
                reportRepository.findByWantedIdInAndIsHandledFalseOrderByCreatedAt(
                        posts.getContent().stream().map(LivestockWanted::getId).toList()), LivestockReport::getWantedId);
        return PageDTO.of(posts, w -> new ListingReviewDTO(null, LivestockMapper.toDTO(w, null, null), w.getNote(), null,
                List.of(), w.getOwnerName(), phoneOf(w), w.getStatusNote(), reports.getOrDefault(w.getId(), List.of())));
    }

    private static Map<UUID, List<ListingReviewDTO.Report>> byListing(
            List<LivestockReport> reports, Function<LivestockReport, UUID> listing) {
        return reports.stream().collect(Collectors.groupingBy(listing, Collectors.mapping(
                r -> new ListingReviewDTO.Report(r.getReason(), r.getNote(), r.getCreatedAt()), Collectors.toList())));
    }

    private String phoneOf(Listing listing) {
        return userRepository.findByUserId(listing.getOwnerId()).map(User::getPhone).orElse(null);
    }

    /** Also of an animal that others no longer see. */
    @Transactional(readOnly = true)
    public PhotoDataDTO getPhoto(UUID photoId) {
        return photoRepository.findById(photoId).map(p -> new PhotoDataDTO(Base64Image.encode(p.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
    }

    @Transactional
    public void decideAnimal(UUID animalId, ListingDecisionDTO dto) {
        LivestockAnimal animal = lock.animal(animalId);
        decide(animal, dto);
        if (dto.decision() == ListingDecision.REMOVE) requestService.closeRequestsAbove(animal, 0);
    }

    @Transactional
    public void decideWanted(UUID wantedId, ListingDecisionDTO dto) {
        decide(lock.wanted(wantedId), dto);
    }

    private void decide(Listing listing, ListingDecisionDTO dto) {
        boolean removed = listing.getStatus() == ListingStatus.REMOVED;
        switch (dto.decision()) {
            case KEEP -> {
            }
            case REMOVE -> {
                if (removed) throw new BusinessRuleException(CHANGED);
                String note = ListingRules.trimmed(dto.note());
                if (note == null) throw new BusinessRuleException("Please give a reason");
                listing.setStatus(ListingStatus.REMOVED);
                listing.setStatusNote(note);
                notices.aboutListing(LivestockEventType.REMOVED, listing);
            }
            case RESTORE -> {
                if (!removed) throw new BusinessRuleException(CHANGED);
                listing.setStatusNote(null);
                listing.setStatus(listing.getQuantity() > 0 ? ListingStatus.ACTIVE : ListingStatus.CLOSED);
                // The time it was hidden should not count
                if (listing.getQuantity() > 0) rules.renew(listing);
                notices.aboutListing(LivestockEventType.RESTORED, listing);
            }
        }
        reportRepository.markHandled(listing.getId());
    }
}
