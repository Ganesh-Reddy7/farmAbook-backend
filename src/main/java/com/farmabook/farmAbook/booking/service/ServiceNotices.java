package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.NewNoticesDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.dto.ServiceNoticeDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceEvent;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.event.BookingChangedEvent;
import com.farmabook.farmAbook.booking.repository.ServiceEventRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Keeps the steps of bookings, tells the other side about them, and also other modules. */
@Service
public class ServiceNotices {

    private final ServiceEventRepository eventRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ServiceNotices(ServiceEventRepository eventRepository, ApplicationEventPublisher eventPublisher) {
        this.eventRepository = eventRepository;
        this.eventPublisher = eventPublisher;
    }

    void toProvider(ServiceEventType type, ServiceBooking booking) {
        save(type, booking, null, booking.providerId(), booking.getFarmerName());
    }

    void toFarmer(ServiceEventType type, ServiceBooking booking) {
        save(type, booking, null, booking.getFarmerId(), booking.getOffering().getProvider().getName());
    }

    void aboutService(ServiceEventType type, ServiceOffering offering) {
        save(type, null, offering, offering.getProvider().getUserId(), null);
    }

    private void save(ServiceEventType type, ServiceBooking booking, ServiceOffering offering, UUID recipient, String person) {
        ServiceEvent event = new ServiceEvent();
        event.setType(type);
        event.setBooking(booking);
        event.setOffering(offering);
        event.setRecipientId(recipient);
        event.setPerson(person);
        eventRepository.save(event);
        if (booking != null) eventPublisher.publishEvent(new BookingChangedEvent(booking, type));
    }

    @Transactional(readOnly = true)
    public PageDTO<ServiceNoticeDTO> getMine(UUID userId, int page) {
        return PageDTO.of(eventRepository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                ServiceNotices::toDTO);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        eventRepository.markAllRead(userId);
    }

    /** Without a time only tells the phone where to begin. */
    @Transactional(readOnly = true)
    public NewNoticesDTO getNew(UUID userId, LocalDateTime since) {
        LocalDateTime until = LocalDateTime.now();
        List<ServiceEvent> events = since == null ? List.of()
                : eventRepository.findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(userId, since);
        return new NewNoticesDTO(events.isEmpty() ? null : toDTO(events.get(0)), events.size(), until);
    }

    long countUnread(UUID userId) {
        return eventRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    private static ServiceNoticeDTO toDTO(ServiceEvent e) {
        ServiceBooking b = e.getBooking();
        if (b == null) {
            return new ServiceNoticeDTO(e.getId(), e.getType(), null, BookingSide.PROVIDER, null,
                    e.getOffering().getType().getName().text(), null, null, e.getIsRead(), e.getCreatedAt());
        }
        return new ServiceNoticeDTO(e.getId(), e.getType(), b.getId(),
                e.getRecipientId().equals(b.getFarmerId()) ? BookingSide.FARMER : BookingSide.PROVIDER, e.getPerson(),
                b.getWork().getName().text(), b.getDay(), b.getStartTime(), e.getIsRead(), e.getCreatedAt());
    }
}
