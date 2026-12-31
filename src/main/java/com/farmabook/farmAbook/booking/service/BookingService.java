package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.BookingMoveDTO;
import com.farmabook.farmAbook.booking.dto.BookingRatingDTO;
import com.farmabook.farmAbook.booking.dto.BookingReasonDTO;
import com.farmabook.farmAbook.booking.dto.BookingRequestDTO;
import com.farmabook.farmAbook.booking.dto.BookingResultDTO;
import com.farmabook.farmAbook.booking.dto.DaySlotsDTO;
import com.farmabook.farmAbook.booking.dto.TripRequestDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceRating;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.entity.Trip;
import com.farmabook.farmAbook.booking.entity.WorkPrice;
import com.farmabook.farmAbook.booking.enums.BookingSide;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.CancelReason;
import com.farmabook.farmAbook.booking.enums.PriceUnit;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceRatingRepository;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Creates bookings and moves them through their steps. Every step locks the booking first and checks its status.
 * Where a time or a counter of the offering is needed too, the offering is locked after the booking.
 */
@Service
public class BookingService {

    static final int HOURS_TO_ANSWER = 24;

    /** So that nobody takes the times of many providers and then keeps only one. */
    static final int MOST_REQUESTS = 5;

    /** Accepted work that nobody finished is closed after this time. */
    static final int DAYS_TO_FINISH = 7;

    private static final String CHANGED = "This booking has changed in the meantime";
    private static final String TAKEN = "Please choose another time, this one is taken";

    private final ServiceBookingRepository bookingRepository;
    private final OfferingLock offeringLock;
    private final ProviderCalendars calendars;
    private final ServiceRatingRepository ratingRepository;
    private final ServiceCatalog catalog;
    private final ServiceNotices notices;
    private final PincodeService pincodeService;
    private final FarmerAccessService farmerAccessService;

    public BookingService(ServiceBookingRepository bookingRepository, OfferingLock offeringLock,
                          ProviderCalendars calendars,
                          ServiceRatingRepository ratingRepository, ServiceCatalog catalog,
                          ServiceNotices notices, PincodeService pincodeService, FarmerAccessService farmerAccessService) {
        this.bookingRepository = bookingRepository;
        this.offeringLock = offeringLock;
        this.calendars = calendars;
        this.ratingRepository = ratingRepository;
        this.catalog = catalog;
        this.notices = notices;
        this.pincodeService = pincodeService;
        this.farmerAccessService = farmerAccessService;
    }

    @Transactional
    public UUID book(UUID userId, BookingRequestDTO dto) {
        User farmer = farmerAccessService.requireFarmer(userId).getUser();
        Pincode pincode = pincodeService.require(dto.pincode());
        ServiceOffering offering = offeringLock.lock(dto.offeringId());
        if (offering.getProvider().getUserId().equals(userId)) {
            throw new BusinessRuleException("You cannot book your own service");
        }
        requireBookable(offering);
        ServiceWork work = catalog.works().get(dto.workCode());
        WorkPrice price = offering.getPrices().get(dto.workCode());
        if (work == null || price == null) {
            throw new BusinessRuleException("This service is not available at the moment");
        }
        boolean workers = work.getUnit() == PriceUnit.WORKER_DAY;
        Trip trip = work.getUnit() == PriceUnit.KM ? readTrip(dto, price) : null;
        BigDecimal quantity = dto.quantity();
        if (workers) {
            if (dto.workers() == null || dto.days() == null) {
                throw new BusinessRuleException("Please choose the number of workers and days");
            }
            quantity = BigDecimal.valueOf(dto.workers() * dto.days());
        } else if (quantity == null && trip != null) {
            quantity = BigDecimal.valueOf(PincodeService.roadKilometres(pincode, trip.getToPincode()));
        }
        if (quantity == null) throw new BusinessRuleException("Quantity is required");
        if (!price.accepts(workers ? BigDecimal.valueOf(dto.workers()) : quantity)) {
            throw new BusinessRuleException("The quantity is outside what this provider accepts");
        }
        if (ServiceSearch.kilometres(pincode.distanceTo(offering.getProvider().getBase())) > offering.getProvider().getRadiusKm()) {
            throw new BusinessRuleException("This provider does not travel to your PIN code");
        }
        if (bookingRepository.countByFarmerIdAndStatus(userId, BookingStatus.REQUESTED) >= MOST_REQUESTS) {
            throw new BusinessRuleException("You have too many open requests");
        }
        ServiceBooking booking = new ServiceBooking();
        booking.setOffering(offering);
        booking.setFarmerId(userId);
        if (workers) {
            booking.setWorkers(dto.workers());
            booking.setDays(dto.days());
        }
        takeTime(booking, dto.day(), dto.start());
        booking.setBookingNo(bookingRepository.nextNumber());
        booking.setWork(work);
        booking.setFarmerName(farmer.getUsername());
        booking.setFarmerPhone(farmer.getPhone());
        booking.setPincode(pincode);
        booking.setPlace(dto.place().trim());
        booking.setNote(dto.note() == null || dto.note().isBlank() ? null : dto.note().trim());
        booking.setTrip(trip);
        booking.setPrice(price.price());
        booking.setQuantity(quantity);
        booking.setAmount(price.amount(quantity));
        bookingRepository.save(booking);
        notices.toProvider(ServiceEventType.REQUESTED, booking);
        return booking.getId();
    }

    @Transactional
    public void accept(UUID userId, UUID bookingId) {
        ServiceBooking booking = lockAs(BookingSide.PROVIDER, userId, bookingId, BookingStatus.REQUESTED);
        // The job that closes old requests runs only every few minutes
        if (booking.getAnswerBy().isBefore(SlotCalendar.now())) throw new BusinessRuleException(CHANGED);
        booking.setStatus(BookingStatus.ACCEPTED);
        notices.toFarmer(ServiceEventType.ACCEPTED, booking);
    }

    @Transactional
    public void decline(UUID userId, UUID bookingId, BookingReasonDTO dto) {
        ServiceBooking booking = lockAs(BookingSide.PROVIDER, userId, bookingId, BookingStatus.REQUESTED);
        close(booking, BookingStatus.DECLINED, BookingSide.PROVIDER, dto);
        notices.toFarmer(ServiceEventType.DECLINED, booking);
    }

    /** A provider declines a request and cancels only what was accepted. */
    @Transactional
    public void cancel(UUID userId, UUID bookingId, BookingReasonDTO dto) {
        ServiceBooking booking = lock(bookingId);
        BookingSide side = sideOf(userId, booking);
        requireStatus(booking, side == BookingSide.FARMER
                ? List.of(BookingStatus.REQUESTED, BookingStatus.ACCEPTED) : List.of(BookingStatus.ACCEPTED));
        close(booking, BookingStatus.CANCELLED, side, dto);
        if (side == BookingSide.FARMER) notices.toProvider(ServiceEventType.CANCELLED, booking);
        else notices.toFarmer(ServiceEventType.CANCELLED, booking);
    }

    /** The provider has to agree to the new time again. */
    @Transactional
    public void move(UUID userId, UUID bookingId, BookingMoveDTO dto) {
        ServiceBooking booking = lockAs(BookingSide.FARMER, userId, bookingId, BookingStatus.REQUESTED, BookingStatus.ACCEPTED);
        requireBookable(offeringLock.lock(booking.getOffering().getId()));
        takeTime(booking, dto.day(), dto.start());
        booking.setStatus(BookingStatus.REQUESTED);
        notices.toProvider(ServiceEventType.MOVED, booking);
    }

    @Transactional
    public void start(UUID userId, UUID bookingId) {
        ServiceBooking booking = lockAs(BookingSide.PROVIDER, userId, bookingId, BookingStatus.ACCEPTED);
        requireDayReached(booking);
        booking.setStatus(BookingStatus.STARTED);
        notices.toFarmer(ServiceEventType.STARTED, booking);
    }

    @Transactional
    public void complete(UUID userId, UUID bookingId, BookingResultDTO dto) {
        ServiceBooking booking = lockAs(BookingSide.PROVIDER, userId, bookingId, BookingStatus.ACCEPTED, BookingStatus.STARTED);
        requireDayReached(booking);
        ServiceOffering offering = offeringLock.lock(booking.getOffering().getId());
        booking.setFinalQuantity(dto.quantity());
        booking.setFinalAmount(dto.amount());
        booking.setStatus(BookingStatus.COMPLETED);
        if (dto.paid()) booking.setPaidAt(LocalDateTime.now());
        offering.setJobsDone(offering.getJobsDone() + 1);
        notices.toFarmer(ServiceEventType.COMPLETED, booking);
    }

    @Transactional
    public void markPaid(UUID userId, UUID bookingId) {
        ServiceBooking booking = lockAs(BookingSide.PROVIDER, userId, bookingId, BookingStatus.COMPLETED);
        if (booking.getPaidAt() != null) throw new BusinessRuleException(CHANGED);
        booking.setPaidAt(LocalDateTime.now());
        notices.toFarmer(ServiceEventType.PAID, booking);
    }

    @Transactional
    public void rate(UUID userId, UUID bookingId, BookingRatingDTO dto) {
        ServiceBooking booking = lockAs(BookingSide.FARMER, userId, bookingId, BookingStatus.COMPLETED);
        if (ratingRepository.existsById(bookingId)) {
            throw new BusinessRuleException("You already rated this booking");
        }
        ServiceOffering offering = offeringLock.lock(booking.getOffering().getId());
        ServiceRating rating = new ServiceRating();
        rating.setBookingId(bookingId);
        rating.setOfferingId(offering.getId());
        rating.setFarmerName(booking.getFarmerName());
        rating.setStars(dto.stars());
        rating.setComment(dto.comment() == null || dto.comment().isBlank() ? null : dto.comment().trim());
        ratingRepository.save(rating);
        offering.setRatingTotal(offering.getRatingTotal() + dto.stars());
        offering.setRatingCount(offering.getRatingCount() + 1);
        notices.toProvider(ServiceEventType.RATED, booking);
    }

    /** Closes a request nobody answered, or accepted work nobody finished. Does nothing when that has changed. */
    @Transactional
    public void expire(UUID bookingId) {
        ServiceBooking booking = lock(bookingId);
        boolean unanswered = booking.getStatus() == BookingStatus.REQUESTED
                && booking.getAnswerBy().isBefore(SlotCalendar.now());
        boolean forgotten = (booking.getStatus() == BookingStatus.ACCEPTED || booking.getStatus() == BookingStatus.STARTED)
                && booking.lastDay().isBefore(SlotCalendar.today().minusDays(DAYS_TO_FINISH));
        if (!unanswered && !forgotten) return;
        booking.setStatus(BookingStatus.EXPIRED);
        notices.toFarmer(ServiceEventType.EXPIRED, booking);
    }

    /** For a user who closed the account. The other side is told. */
    @Transactional
    public void cancelOfClosedAccount(UUID bookingId, boolean ofFarmer) {
        ServiceBooking booking = lock(bookingId);
        if (!BookingStatus.OPEN.contains(booking.getStatus())) return;
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setReason(CancelReason.OTHER);
        if (ofFarmer) notices.toProvider(ServiceEventType.CANCELLED, booking);
        else notices.toFarmer(ServiceEventType.CANCELLED, booking);
    }

    private Trip readTrip(BookingRequestDTO dto, WorkPrice price) {
        TripRequestDTO trip = dto.trip();
        if (trip == null) throw new BusinessRuleException("Please enter where the goods go");
        if (price.maxLoad() != null && trip.loadQuintals().compareTo(price.maxLoad()) > 0) {
            throw new BusinessRuleException("This load is too heavy for the vehicle");
        }
        return new Trip(pincodeService.require(trip.toPincode()), trip.toPlace().trim(), trip.goods().trim(),
                trip.loadQuintals(), price.minCharge());
    }

    /** Takes a free time for the booking. The offering must be locked. */
    private void takeTime(ServiceBooking booking, LocalDate day, LocalTime start) {
        ServiceOffering offering = booking.getOffering();
        List<ServiceBooking> others = calendars.bookings(List.of(offering)).stream()
                .filter(other -> !other.getId().equals(booking.getId())).toList();
        OtherWork.Machines machines = calendars.machines(List.of(offering))
                .getOrDefault(offering.getId(), OtherWork.Machines.NONE);
        DaySlotsDTO.Slot slot = new SlotCalendar(offering, others, machines, SlotCalendar.now())
                .findFree(day, start, booking.getDays(), booking.places())
                .orElseThrow(() -> new BusinessRuleException(TAKEN));
        boolean twice = others.stream().anyMatch(other -> other.getFarmerId().equals(booking.getFarmerId())
                && !other.getDay().isAfter(day.plusDays(booking.getDays() - 1)) && !other.lastDay().isBefore(day)
                && other.getStartTime().isBefore(slot.end()) && other.getEndTime().isAfter(slot.start()));
        if (twice) throw new BusinessRuleException("You already have a booking at this time");
        booking.setDay(day);
        booking.setStartTime(slot.start());
        booking.setEndTime(slot.end());
        LocalDateTime latest = SlotCalendar.now().plusHours(HOURS_TO_ANSWER);
        booking.setAnswerBy(latest.isBefore(booking.begins()) ? latest : booking.begins());
    }

    private static void close(ServiceBooking booking, BookingStatus status, BookingSide side, BookingReasonDTO dto) {
        if (!dto.reason().fits(side) || dto.reason().isMissing() && booking.begins().isAfter(SlotCalendar.now())) {
            throw new BusinessRuleException("Please choose another reason");
        }
        booking.setStatus(status);
        booking.setReason(dto.reason());
        booking.setReasonNote(dto.note() == null || dto.note().isBlank() ? null : dto.note().trim());
    }

    private static void requireDayReached(ServiceBooking booking) {
        if (booking.getDay().isAfter(SlotCalendar.today())) {
            throw new BusinessRuleException("The day of this booking has not come yet");
        }
    }

    private static void requireBookable(ServiceOffering offering) {
        if (!offering.isBookable()) throw new BusinessRuleException("This service is not available at the moment");
    }

    private ServiceBooking lock(UUID id) {
        return bookingRepository.lock(id).orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private ServiceBooking lockAs(BookingSide side, UUID userId, UUID bookingId, BookingStatus... allowed) {
        ServiceBooking booking = lock(bookingId);
        if (sideOf(userId, booking) != side) throw new ResourceNotFoundException("Booking not found");
        requireStatus(booking, List.of(allowed));
        return booking;
    }

    private static void requireStatus(ServiceBooking booking, List<BookingStatus> allowed) {
        if (!allowed.contains(booking.getStatus())) throw new BusinessRuleException(CHANGED);
    }

    /** Others do not even learn that the booking exists. */
    static BookingSide sideOf(UUID userId, ServiceBooking booking) {
        if (booking.getFarmerId().equals(userId)) return BookingSide.FARMER;
        if (booking.providerId().equals(userId)) return BookingSide.PROVIDER;
        throw new ResourceNotFoundException("Booking not found");
    }
}
