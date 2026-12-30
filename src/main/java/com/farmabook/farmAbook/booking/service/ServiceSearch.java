package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.DaySlotsDTO;
import com.farmabook.farmAbook.booking.dto.OfferingDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.dto.ProviderCardDTO;
import com.farmabook.farmAbook.booking.dto.ReviewDTO;
import com.farmabook.farmAbook.booking.dto.WorkPriceDTO;
import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.booking.enums.ProviderSort;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceOfferingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceRatingRepository;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Finds who comes to a PIN code, and when they have time. */
@Service
public class ServiceSearch {

    private static final int PAGE = 20;

    private final ServiceOfferingRepository offeringRepository;
    private final ServiceBookingRepository bookingRepository;
    private final ServiceRatingRepository ratingRepository;
    private final ServiceCatalog catalog;
    private final PincodeService pincodeService;

    public ServiceSearch(ServiceOfferingRepository offeringRepository, ServiceBookingRepository bookingRepository,
                         ServiceRatingRepository ratingRepository, ServiceCatalog catalog, PincodeService pincodeService) {
        this.offeringRepository = offeringRepository;
        this.bookingRepository = bookingRepository;
        this.ratingRepository = ratingRepository;
        this.catalog = catalog;
        this.pincodeService = pincodeService;
    }

    /**
     * @param work only who does this work, null for all
     * @param day  only who has time on this day, null for all
     */
    @Transactional
    public PageDTO<ProviderCardDTO> findProviders(String type, String work, String pincode, LocalDate day,
                                                  ProviderSort sort, int page) {
        pincodeService.require(pincode);
        // There are few in one region, so everything is compared here and not in the database
        Map<UUID, Double> distances = new HashMap<>();
        offeringRepository.findNearby(type, work, pincode).forEach(n -> distances.put(n.getId(), n.getDistance()));
        List<ServiceOffering> offerings = offeringRepository.findByIdIn(List.copyOf(distances.keySet()));
        Map<UUID, SlotCalendar> calendars = calendars(offerings);
        Map<String, ServiceWork> works = catalog.works();
        LocalDate today = SlotCalendar.today();

        List<ProviderCardDTO> cards = new ArrayList<>();
        for (ServiceOffering offering : offerings) {
            SlotCalendar calendar = calendars.get(offering.getId());
            if (day != null && calendar.nextFree(day, 1).isEmpty()) continue;
            WorkPriceDTO price = ServiceCatalog.pricesOf(offering, works).stream()
                    .filter(p -> work == null || p.workCode().equals(work))
                    .min(Comparator.comparing(WorkPriceDTO::price)).orElse(null);
            if (price == null) continue;
            ServiceProvider provider = offering.getProvider();
            cards.add(new ProviderCardDTO(offering.getId(), provider.getName(), provider.getBase().getPlace(),
                    provider.getBase().getDistrict(), kilometres(distances.get(offering.getId())), offering.getRating(),
                    offering.getRatingCount(), offering.getJobsDone(), price.price(), price.unit(), price.name(),
                    calendar.nextFree(day != null ? day : today, SlotCalendar.DAYS_AHEAD + 1).orElse(null)));
        }
        cards.sort(order(sort));
        int from = Math.min(page * PAGE, cards.size());
        int to = Math.min(from + PAGE, cards.size());
        return new PageDTO<>(List.copyOf(cards.subList(from, to)), to < cards.size());
    }

    /** Who has the same comes nearest first, and the name keeps pages apart. */
    private static Comparator<ProviderCardDTO> order(ProviderSort sort) {
        Comparator<ProviderCardDTO> nearest = Comparator.comparing(ProviderCardDTO::distanceKm)
                .thenComparing(ProviderCardDTO::name).thenComparing(ProviderCardDTO::offeringId);
        return switch (sort) {
            case NEAREST -> nearest;
            case EARLIEST -> Comparator.comparing(ProviderCardDTO::nextFree, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(nearest);
            case CHEAPEST -> Comparator.comparing(ProviderCardDTO::price).thenComparing(nearest);
            case BEST_RATED -> Comparator.comparing(ProviderCardDTO::rating, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(ProviderCardDTO::ratingCount, Comparator.reverseOrder()).thenComparing(nearest);
        };
    }

    @Transactional
    public OfferingDTO getOffering(UUID userId, UUID offeringId, String pincode) {
        ServiceOffering offering = requireVisible(userId, offeringId);
        ServiceProvider provider = offering.getProvider();
        Pincode base = provider.getBase();
        Integer distance = pincodeService.find(pincode).map(p -> kilometres(p.distanceTo(base))).orElse(null);
        return new OfferingDTO(offering.getId(), offering.getType().getCode(), offering.getType().getName().text(),
                provider.getName(), provider.getAbout(), base.getPlace(), base.getDistrict(), provider.getRadiusKm(),
                distance, distance != null && distance <= provider.getRadiusKm(), offering.isBookable(),
                provider.getUserId().equals(userId), offering.getMachines(), offering.getRating(),
                offering.getRatingCount(), offering.getJobsDone(), ServiceCatalog.pricesOf(offering, catalog.works()),
                ratingRepository.findTop20ByOfferingIdOrderByCreatedAtDesc(offeringId).stream().map(ReviewDTO::of).toList());
    }

    @Transactional(readOnly = true)
    public List<DaySlotsDTO> getSlots(UUID userId, UUID offeringId) {
        ServiceOffering offering = requireVisible(userId, offeringId);
        if (!offering.isBookable()) return List.of();
        return calendars(List.of(offering)).get(offeringId).days(SlotCalendar.today(), SlotCalendar.DAYS_AHEAD + 1);
    }

    /** The calendar with everything booked from today on. */
    Map<UUID, SlotCalendar> calendars(Collection<ServiceOffering> offerings) {
        if (offerings.isEmpty()) return Map.of();
        LocalDateTime now = SlotCalendar.now();
        LocalDate today = now.toLocalDate();
        Map<UUID, List<ServiceBooking>> bookings = bookingRepository.findByOffering_IdInAndStatusInAndDayBetween(
                        offerings.stream().map(ServiceOffering::getId).toList(), BookingStatus.OPEN, today,
                        today.plusDays(SlotCalendar.DAYS_AHEAD))
                .stream().collect(Collectors.groupingBy(b -> b.getOffering().getId()));
        return offerings.stream().collect(Collectors.toMap(ServiceOffering::getId,
                o -> new SlotCalendar(o, bookings.getOrDefault(o.getId(), List.of()), now)));
    }

    /** Whole kilometres, as the positions of PIN codes are not more exact. */
    static int kilometres(double distance) {
        return (int) Math.round(distance);
    }

    /** Services that wait for an admin are only for the provider. */
    private ServiceOffering requireVisible(UUID userId, UUID offeringId) {
        return offeringRepository.findById(offeringId)
                .filter(o -> o.getStatus() == OfferingStatus.APPROVED || o.getProvider().getUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
    }
}
