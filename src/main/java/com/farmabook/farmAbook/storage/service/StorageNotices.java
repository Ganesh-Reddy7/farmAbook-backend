package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.storage.dto.NewStorageNoticesDTO;
import com.farmabook.farmAbook.storage.dto.StorageNoticeDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.entity.StorageEvent;
import com.farmabook.farmAbook.storage.enums.StorageEventType;
import com.farmabook.farmAbook.storage.enums.StorageSide;
import com.farmabook.farmAbook.storage.repository.StorageEventRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Keeps the steps of bookings and tells the other side about them. */
@Service
public class StorageNotices {

    private final StorageEventRepository eventRepository;

    public StorageNotices(StorageEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    void toOwner(StorageEventType type, StorageBooking booking) {
        save(type, booking, booking.getStorage(), booking.getStorage().getOwnerId(), booking.getFarmerName());
    }

    void toFarmer(StorageEventType type, StorageBooking booking) {
        save(type, booking, booking.getStorage(), booking.getFarmerId(), booking.getStorage().getName());
    }

    void aboutStorage(StorageEventType type, Storage storage) {
        save(type, null, storage, storage.getOwnerId(), null);
    }

    private void save(StorageEventType type, StorageBooking booking, Storage storage, UUID recipient, String person) {
        StorageEvent event = new StorageEvent();
        event.setType(type);
        event.setBooking(booking);
        event.setStorage(storage);
        event.setRecipientId(recipient);
        event.setPerson(person);
        eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public PageDTO<StorageNoticeDTO> getMine(UUID userId, int page) {
        return PageDTO.of(eventRepository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                StorageNotices::toDTO);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        eventRepository.markAllRead(userId);
    }

    /** Without a time only tells the phone where to begin. */
    @Transactional(readOnly = true)
    public NewStorageNoticesDTO getNew(UUID userId, LocalDateTime since) {
        LocalDateTime until = LocalDateTime.now();
        List<StorageEvent> events = since == null ? List.of()
                : eventRepository.findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(userId, since);
        return new NewStorageNoticesDTO(events.isEmpty() ? null : toDTO(events.get(0)), events.size(), until);
    }

    long countUnread(UUID userId) {
        return eventRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    private static StorageNoticeDTO toDTO(StorageEvent e) {
        StorageBooking b = e.getBooking();
        Storage s = e.getStorage();
        return new StorageNoticeDTO(e.getId(), e.getType(), b == null ? null : b.getId(), s.getId(),
                e.getRecipientId().equals(s.getOwnerId()) ? StorageSide.OWNER : StorageSide.FARMER, e.getPerson(),
                s.getName(), b == null ? null : b.getGoods(), b == null ? null : b.getToDay(), e.getIsRead(),
                e.getCreatedAt());
    }
}
