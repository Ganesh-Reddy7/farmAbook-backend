package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.storage.dto.StorageBookingDTO;
import com.farmabook.farmAbook.storage.dto.StorageBookingDetailDTO;
import com.farmabook.farmAbook.storage.dto.StorageSummaryDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.entity.StorageEvent;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;
import com.farmabook.farmAbook.storage.enums.StorageEventType;
import com.farmabook.farmAbook.storage.enums.StorageSide;
import com.farmabook.farmAbook.storage.enums.StorageStatus;
import com.farmabook.farmAbook.storage.repository.StorageBookingRepository;
import com.farmabook.farmAbook.storage.repository.StorageEventRepository;
import com.farmabook.farmAbook.storage.repository.StorageRatingRepository;
import com.farmabook.farmAbook.storage.repository.StorageRepository;
import com.farmabook.farmAbook.storage.repository.StorageWithdrawalRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class StorageBookingQueryService {

    private static final int PAGE = 20;

    private final StorageBookingRepository bookingRepository;
    private final StorageRepository storageRepository;
    private final StorageWithdrawalRepository withdrawalRepository;
    private final StorageRatingRepository ratingRepository;
    private final StorageEventRepository eventRepository;
    private final StorageNotices notices;

    public StorageBookingQueryService(StorageBookingRepository bookingRepository, StorageRepository storageRepository,
                                      StorageWithdrawalRepository withdrawalRepository,
                                      StorageRatingRepository ratingRepository, StorageEventRepository eventRepository,
                                      StorageNotices notices) {
        this.bookingRepository = bookingRepository;
        this.storageRepository = storageRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.ratingRepository = ratingRepository;
        this.eventRepository = eventRepository;
        this.notices = notices;
    }

    /** The latest first. */
    @Transactional(readOnly = true)
    public PageDTO<StorageBookingDTO> getMine(UUID userId, StorageSide side, List<StorageBookingStatus> status, int page) {
        List<StorageBookingStatus> wanted = status == null || status.isEmpty()
                ? List.of(StorageBookingStatus.values()) : status;
        Pageable pageable = PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "bookingNo"));
        return PageDTO.of(side == StorageSide.FARMER
                ? bookingRepository.findByFarmerIdAndStatusIn(userId, wanted, pageable)
                : bookingRepository.findByStorage_OwnerIdAndStatusIn(userId, wanted, pageable), b -> toDTO(b, side));
    }

    @Transactional(readOnly = true)
    public StorageBookingDetailDTO getDetail(UUID userId, UUID bookingId) {
        StorageBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        StorageSide side = StorageBookingService.sideOf(userId, b);
        Storage s = b.getStorage();
        return new StorageBookingDetailDTO(toDTO(b, side), s.getPincode().getPincode(), s.getPlace(), s.getOpensAt(),
                s.getClosesAt(), b.getLot(), b.getStoredAt(), b.getExtraMonths() == null ? null : (int) b.getExtraMonths(),
                b.getStatus() == StorageBookingStatus.STORED ? b.dueOn(StorageSpace.today()) : null, b.getNote(),
                b.getReasonNote(), ratingRepository.existsById(bookingId),
                withdrawalRepository.findByBookingIdOrderByCreatedAt(bookingId).stream()
                        .map(w -> new StorageBookingDetailDTO.Withdrawal(w.getQuantity(), w.getNote(), w.getCreatedAt()))
                        .toList(),
                stepsOf(bookingId));
    }

    /** What is told to both sides is shown once. */
    private List<StorageBookingDetailDTO.Step> stepsOf(UUID bookingId) {
        List<StorageBookingDetailDTO.Step> steps = new ArrayList<>();
        for (StorageEvent e : eventRepository.findByBooking_IdOrderByCreatedAtAsc(bookingId)) {
            boolean twice = (e.getType() == StorageEventType.EXPIRED || e.getType() == StorageEventType.CANCELLED)
                    && steps.stream().anyMatch(s -> s.type() == e.getType());
            if (e.getType().isStep() && !twice) {
                steps.add(new StorageBookingDetailDTO.Step(e.getType(), e.getCreatedAt()));
            }
        }
        return steps;
    }

    /** Whether the user stored something there and took it out again. */
    @Transactional(readOnly = true)
    public boolean isDoneFor(UUID farmerId, UUID bookingId) {
        return bookingRepository.findById(bookingId).filter(b -> b.getFarmerId().equals(farmerId)
                && b.getStatus() == StorageBookingStatus.COMPLETED).isPresent();
    }

    @Transactional(readOnly = true)
    public StorageSummaryDTO getSummary(UUID userId, boolean admin) {
        return new StorageSummaryDTO(bookingRepository.countToAnswer(userId),
                bookingRepository.countByFarmerIdAndStatus(userId, StorageBookingStatus.STORED),
                notices.countUnread(userId), admin ? storageRepository.countByStatus(StorageStatus.PENDING) : 0);
    }

    private static StorageBookingDTO toDTO(StorageBooking b, StorageSide side) {
        Storage s = b.getStorage();
        boolean owner = side == StorageSide.OWNER;
        return new StorageBookingDTO(b.getId(), b.getBookingNo(), side, s.getId(), s.getType().getCode(), s.getName(),
                StorageMapper.region(s.getPincode()), owner ? b.getFarmerName() : s.getName(),
                owner ? b.getFarmerPhone() : s.getPhone(), b.getGoods(), b.getQuantity(), b.getBags(), b.getRemaining(),
                b.getFromDay(), b.getToDay(), b.getMonths(), b.getPrice(), b.getHandling(), b.getAmount(),
                b.getFinalAmount(), b.getPaidAt(), b.getStatus(), b.getAnswerBy(), b.getCreatedAt());
    }
}
