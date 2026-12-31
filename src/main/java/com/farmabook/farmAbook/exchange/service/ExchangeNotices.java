package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.exchange.dto.ExchangeNoticeDTO;
import com.farmabook.farmAbook.exchange.dto.NewExchangeNoticesDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.entity.ExchangeEvent;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;
import com.farmabook.farmAbook.exchange.repository.ExchangeEventRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Keeps the steps of deals and tells the other side about them. */
@Service
public class ExchangeNotices {

    private final ExchangeEventRepository eventRepository;

    public ExchangeNotices(ExchangeEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    void toOwner(ExchangeEventType type, ExchangeDeal deal) {
        save(type, deal, deal.getItem(), deal.getItem().getOwnerId(), deal.getTakerName());
    }

    void toTaker(ExchangeEventType type, ExchangeDeal deal) {
        save(type, deal, deal.getItem(), deal.getTakerId(), deal.getItem().getOwnerName());
    }

    void aboutItem(ExchangeEventType type, ExchangeItem item) {
        save(type, null, item, item.getOwnerId(), null);
    }

    private void save(ExchangeEventType type, ExchangeDeal deal, ExchangeItem item, UUID recipient, String person) {
        ExchangeEvent event = new ExchangeEvent();
        event.setType(type);
        event.setDeal(deal);
        event.setItem(item);
        event.setRecipientId(recipient);
        event.setPerson(person);
        eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public PageDTO<ExchangeNoticeDTO> getMine(UUID userId, int page) {
        return PageDTO.of(eventRepository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                ExchangeNotices::toDTO);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        eventRepository.markAllRead(userId);
    }

    /** Without a time only tells the phone where to begin. */
    @Transactional(readOnly = true)
    public NewExchangeNoticesDTO getNew(UUID userId, LocalDateTime since) {
        LocalDateTime until = LocalDateTime.now();
        List<ExchangeEvent> events = since == null ? List.of()
                : eventRepository.findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(userId, since);
        return new NewExchangeNoticesDTO(events.isEmpty() ? null : toDTO(events.get(0)), events.size(), until);
    }

    long countUnread(UUID userId) {
        return eventRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    private static ExchangeNoticeDTO toDTO(ExchangeEvent e) {
        ExchangeDeal d = e.getDeal();
        ExchangeItem item = e.getItem();
        return new ExchangeNoticeDTO(e.getId(), e.getType(), d == null ? null : d.getId(), item.getId(),
                d == null ? null : d.getType(),
                e.getRecipientId().equals(item.getOwnerId()) ? DealSide.OWNER : DealSide.TAKER, e.getPerson(),
                item.getTitle(), d == null ? null : d.getFromDay(), d == null ? null : d.getToDay(), e.getIsRead(),
                e.getCreatedAt());
    }
}
