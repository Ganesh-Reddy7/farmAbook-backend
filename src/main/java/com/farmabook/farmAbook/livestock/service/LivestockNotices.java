package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.livestock.dto.LivestockNoticeDTO;
import com.farmabook.farmAbook.livestock.dto.NewLivestockNoticesDTO;
import com.farmabook.farmAbook.livestock.entity.Listing;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockEvent;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.repository.LivestockEventRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Keeps the steps of requests and tells people what is new. */
@Service
public class LivestockNotices {

    private final LivestockEventRepository eventRepository;

    public LivestockNotices(LivestockEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    void tell(RequestSide side, LivestockEventType type, LivestockRequest request) {
        boolean seller = side == RequestSide.SELLER;
        LivestockAnimal animal = request.getAnimal();
        save(type, request, animal, null, seller ? animal.getOwnerId() : request.getBuyerId(),
                seller ? request.getBuyerName() : animal.getOwnerName());
    }

    void aboutListing(LivestockEventType type, Listing listing) {
        if (listing instanceof LivestockAnimal animal) save(type, null, animal, null, animal.getOwnerId(), null);
        else save(type, null, null, (LivestockWanted) listing, listing.getOwnerId(), null);
    }

    void match(LivestockWanted wanted, LivestockAnimal animal) {
        save(LivestockEventType.MATCH, null, animal, wanted, wanted.getOwnerId(), animal.getOwnerName());
    }

    private void save(LivestockEventType type, LivestockRequest request, LivestockAnimal animal, LivestockWanted wanted,
                      UUID recipient, String person) {
        LivestockEvent event = new LivestockEvent();
        event.setType(type);
        event.setRequest(request);
        event.setAnimal(animal);
        event.setWanted(wanted);
        event.setRecipientId(recipient);
        event.setPerson(person);
        eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public PageDTO<LivestockNoticeDTO> getMine(UUID userId, int page) {
        return PageDTO.of(eventRepository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                LivestockNotices::toDTO);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        eventRepository.markAllRead(userId);
    }

    /** Without a time only tells the phone where to begin. */
    @Transactional(readOnly = true)
    public NewLivestockNoticesDTO getNew(UUID userId, LocalDateTime since) {
        LocalDateTime until = LocalDateTime.now();
        List<LivestockEvent> events = since == null ? List.of()
                : eventRepository.findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(userId, since);
        return new NewLivestockNoticesDTO(events.isEmpty() ? null : toDTO(events.get(0)), events.size(), until);
    }

    long countUnread(UUID userId) {
        return eventRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    private static LivestockNoticeDTO toDTO(LivestockEvent e) {
        LivestockAnimal animal = e.getAnimal();
        Listing about = animal == null ? e.getWanted() : animal;
        boolean seller = animal != null && animal.getOwnerId().equals(e.getRecipientId());
        return new LivestockNoticeDTO(e.getId(), e.getType(), e.getRequest() == null ? null : e.getRequest().getId(),
                animal == null ? null : animal.getId(), e.getWanted() == null ? null : e.getWanted().getId(),
                seller ? RequestSide.SELLER : RequestSide.BUYER, e.getPerson(), about.getKind().getCode(),
                about.getKind().getName().text(), LivestockMapper.breedName(about), e.getIsRead(), e.getCreatedAt());
    }
}
