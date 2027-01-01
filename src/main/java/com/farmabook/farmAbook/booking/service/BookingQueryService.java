package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.BookingDTO;
import com.farmabook.farmAbook.booking.dto.BookingDetailDTO;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.booking.dto.ReviewDTO;
import com.farmabook.farmAbook.booking.dto.ServiceSummaryDTO;
import com.farmabook.farmAbook.booking.dto.TripDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.ServiceRating;
import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.booking.entity.ServiceEvent;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceEventRepository;
import com.farmabook.farmAbook.booking.repository.ServiceOfferingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceProviderRepository;
import com.farmabook.farmAbook.booking.repository.ServiceRatingRepository;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Bookings as their two sides see them. */
@Service
public class BookingQueryService {

    private static final int PAGE = 20;
    private static final Set<BookingStatus> COMING = Set.of(BookingStatus.ACCEPTED, BookingStatus.STARTED);

    private final ServiceBookingRepository bookingRepository;
    private final ServiceRatingRepository ratingRepository;
    private final ServiceEventRepository eventRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceOfferingRepository offeringRepository;
    private final ServiceNotices notices;

    public BookingQueryService(ServiceBookingRepository bookingRepository, ServiceRatingRepository ratingRepository,
                               ServiceEventRepository eventRepository, ServiceProviderRepository providerRepository,
                               ServiceOfferingRepository offeringRepository, ServiceNotices notices) {
        this.bookingRepository = bookingRepository;
        this.ratingRepository = ratingRepository;
        this.eventRepository = eventRepository;
        this.providerRepository = providerRepository;
        this.offeringRepository = offeringRepository;
        this.notices = notices;
    }

    /** What is still to come has the next one first, everything else the latest. */
    @Transactional(readOnly = true)
    public PageDTO<BookingDTO> getMine(UUID userId, BookingSide side, List<BookingStatus> status, int page) {
        List<BookingStatus> wanted = status == null || status.isEmpty() ? List.of(BookingStatus.values()) : status;
        Sort sort = Sort.by("day", "startTime", "bookingNo");
        Pageable pageable = PageRequest.of(page, PAGE,
                BookingStatus.OPEN.containsAll(wanted) ? sort.ascending() : sort.descending());
        Page<ServiceBooking> bookings = side == BookingSide.FARMER
                ? bookingRepository.findByFarmerIdAndStatusIn(userId, wanted, pageable)
                : bookingRepository.findByOffering_Provider_UserIdAndStatusIn(userId, wanted, pageable);
        Set<UUID> rated = ratingRepository.findAllById(bookings.map(ServiceBooking::getId)).stream()
                .map(ServiceRating::getBookingId).collect(Collectors.toSet());
        return PageDTO.of(bookings, b -> toDTO(b, side, rated.contains(b.getId())));
    }

    @Transactional(readOnly = true)
    public BookingDetailDTO getDetail(UUID userId, UUID bookingId) {
        ServiceBooking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        BookingSide side = BookingService.sideOf(userId, booking);
        ReviewDTO review = ratingRepository.findById(bookingId).map(ReviewDTO::of).orElse(null);
        return new BookingDetailDTO(toDTO(booking, side, review != null),
                eventRepository.findByBooking_IdOrderByCreatedAtAsc(bookingId).stream()
                        .map(e -> new BookingDetailDTO.Step(e.getType(), e.getPerson(), e.getCreatedAt())).toList(),
                review);
    }

    @Transactional(readOnly = true)
    public ServiceSummaryDTO getSummary(UUID userId, boolean admin) {
        LocalDate today = SlotCalendar.today();
        ServiceSummaryDTO.Provider provider = null;
        if (providerRepository.existsById(userId)) {
            ServiceBookingRepository.Earned month = bookingRepository.sumEarned(userId, today.withDayOfMonth(1));
            provider = new ServiceSummaryDTO.Provider(
                    bookingRepository.countByOffering_Provider_UserIdAndStatusIn(userId, Set.of(BookingStatus.REQUESTED)),
                    bookingRepository.countOn(userId, today, COMING),
                    bookingRepository.countByOffering_Provider_UserIdAndStatusIn(userId, COMING),
                    month.getJobs(), month.getAmount(), month.getUnpaid());
        }
        return new ServiceSummaryDTO(bookingRepository.countByFarmerIdAndStatusIn(userId, BookingStatus.OPEN),
                notices.countUnread(userId), provider,
                admin ? offeringRepository.countByStatus(OfferingStatus.PENDING) : 0);
    }

    /** For modules that keep the same work. */
    @Transactional(readOnly = true)
    public boolean isPaid(UUID bookingId) {
        return bookingRepository.findById(bookingId).filter(b -> b.getPaidAt() != null).isPresent();
    }

    /**
     * Whether the work this farmer booked is done. For modules that keep its cost: the booking stays locked until the
     * end of the transaction, so that the cost cannot be added twice at the same time.
     */
    @Transactional
    public boolean isDoneFor(UUID farmerId, UUID bookingId) {
        ServiceBooking booking = bookingRepository.lock(bookingId).filter(b -> b.getFarmerId().equals(farmerId))
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        return booking.getStatus() == BookingStatus.COMPLETED;
    }

    /** Whether the provider had agreed before the latest step. For modules that keep the same work. */
    @Transactional(readOnly = true)
    public boolean wasAgreed(UUID bookingId) {
        List<ServiceEvent> steps = eventRepository.findByBooking_IdOrderByCreatedAtAsc(bookingId);
        if (steps.size() < 2) return false;
        ServiceEventType before = steps.get(steps.size() - 2).getType();
        return before == ServiceEventType.ACCEPTED || before == ServiceEventType.STARTED;
    }

    private static BookingDTO toDTO(ServiceBooking b, BookingSide side, boolean rated) {
        ServiceProvider provider = b.getOffering().getProvider();
        boolean contact = BookingStatus.OPEN.contains(b.getStatus()) || b.getStatus() == BookingStatus.COMPLETED;
        String phone = side == BookingSide.FARMER ? provider.getPhone() : b.getFarmerPhone();
        return new BookingDTO(b.getId(), b.getBookingNo(), side, b.getOffering().getId(),
                b.getOffering().getType().getCode(), b.getOffering().getType().getName().text(),
                b.getWork().getCode(), b.getWork().getName().text(), b.getWork().getUnit(),
                side == BookingSide.FARMER ? provider.getName() : b.getFarmerName(), contact ? phone : null,
                b.getDay(), b.getDays(), b.getWorkers(), b.getStartTime(), b.getEndTime(), b.getPincode().getPincode(), b.getPlace(),
                b.getPincode().getDistrict(), ServiceSearch.kilometres(b.getPincode().distanceTo(provider.getBase())),
                b.getNote(), TripDTO.of(b.getTrip()), b.getPrice(), b.getQuantity(), b.getAmount(), b.getFinalQuantity(), b.getFinalAmount(),
                b.getPaidAt(), b.getStatus(), b.getReason(), b.getReasonNote(), b.getAnswerBy(), rated, b.getCreatedAt());
    }
}
