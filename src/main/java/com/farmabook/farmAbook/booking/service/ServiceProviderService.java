package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.MyServicesDTO;
import com.farmabook.farmAbook.booking.dto.OfferingRequestDTO;
import com.farmabook.farmAbook.booking.dto.ProviderRequestDTO;
import com.farmabook.farmAbook.booking.entity.ServiceDocument;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.entity.WeeklySlot;
import com.farmabook.farmAbook.booking.entity.WorkPrice;
import com.farmabook.farmAbook.booking.enums.BookingStatus;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.booking.enums.PriceUnit;
import com.farmabook.farmAbook.booking.repository.ServiceBookingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceDocumentRepository;
import com.farmabook.farmAbook.booking.repository.ServiceOfferingRepository;
import com.farmabook.farmAbook.booking.repository.ServiceProviderRepository;
import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.service.UserService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The provider's own profile, services, times and days off. */
@Service
public class ServiceProviderService {

    /** Also given to farmers who begin to offer something. */
    public static final String ROLE = "SERVICE_PROVIDER";

    private final ServiceProviderRepository providerRepository;
    private final ServiceOfferingRepository offeringRepository;
    private final OfferingLock offeringLock;
    private final ServiceDocumentRepository documentRepository;
    private final ServiceBookingRepository bookingRepository;
    private final ServiceCatalog catalog;
    private final PincodeService pincodeService;
    private final UserRepository userRepository;
    private final UserService userService;

    public ServiceProviderService(ServiceProviderRepository providerRepository, ServiceOfferingRepository offeringRepository,
                                  OfferingLock offeringLock, ServiceDocumentRepository documentRepository,
                                  ServiceBookingRepository bookingRepository, ServiceCatalog catalog,
                                  PincodeService pincodeService, UserRepository userRepository, UserService userService) {
        this.providerRepository = providerRepository;
        this.offeringRepository = offeringRepository;
        this.offeringLock = offeringLock;
        this.documentRepository = documentRepository;
        this.bookingRepository = bookingRepository;
        this.catalog = catalog;
        this.pincodeService = pincodeService;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public MyServicesDTO getMine(UUID userId) {
        return providerRepository.findById(userId).map(this::toDTO).orElseGet(() -> {
            User user = requireUser(userId);
            return new MyServicesDTO(false, user.getUsername(), user.getPhone(), null, null, null, null, null,
                    List.of(), List.of());
        });
    }

    @Transactional
    public MyServicesDTO saveMine(UUID userId, ProviderRequestDTO dto) {
        ServiceProvider provider = providerRepository.findById(userId).orElseGet(() -> {
            userService.assignRole(requireUser(userId), ROLE);
            ServiceProvider created = new ServiceProvider();
            created.setUserId(userId);
            return created;
        });
        provider.setName(dto.name().trim());
        provider.setPhone(dto.phone());
        provider.setAbout(dto.about() == null || dto.about().isBlank() ? null : dto.about().trim());
        provider.setBase(pincodeService.require(dto.pincode()));
        provider.setRadiusKm(dto.radiusKm());
        return toDTO(providerRepository.save(provider));
    }

    /**
     * Prices and times count at once, bookings keep theirs. Another licence has to be approved again, and farmers do
     * not see the service until then.
     */
    @Transactional
    public MyServicesDTO saveOffering(UUID userId, String typeCode, OfferingRequestDTO dto) {
        ServiceProvider provider = requireProvider(userId);
        ServiceOffering offering = offeringRepository.findByProvider_UserIdAndType_Code(userId, typeCode)
                .map(o -> offeringLock.lock(o.getId()))
                .orElseGet(() -> {
                    ServiceOffering created = new ServiceOffering();
                    created.setProvider(provider);
                    created.setType(catalog.requireType(typeCode));
                    return created;
                });
        Map<String, WorkPrice> prices = readPrices(typeCode, dto.prices());
        Set<WeeklySlot> slots = readSlots(dto.slots());
        boolean workers = prices.keySet().stream().anyMatch(code -> catalog.works().get(code).getUnit() == PriceUnit.WORKER_DAY);
        if (workers && !Boolean.TRUE.equals(dto.adultsOnly())) {
            throw new BusinessRuleException("All workers must be 18 or older");
        }
        String licence = workers ? shortened(dto.licenceNumber().trim()) : dto.licenceNumber().trim();
        boolean check = offering.getId() == null || offering.getStatus() == OfferingStatus.REJECTED
                || !licence.equals(offering.getLicenceNumber());
        if (check && dto.document() == null) {
            throw new BusinessRuleException("Please add a photo of the document");
        }
        offering.setLicenceNumber(licence);
        offering.setMachines(dto.machines());
        offering.getPrices().keySet().retainAll(prices.keySet());
        offering.getPrices().putAll(prices);
        offering.getSlots().retainAll(slots);
        offering.getSlots().addAll(slots);
        // What an admin has stopped stays so. A document that waits can be replaced
        boolean submits = offering.getStatus() != OfferingStatus.STOPPED
                && (check || offering.getStatus() == OfferingStatus.PENDING && dto.document() != null);
        if (submits) {
            offering.setStatus(OfferingStatus.PENDING);
            offering.setStatusNote(null);
            offering.setSubmittedAt(SlotCalendar.now());
        }
        offeringRepository.save(offering);
        if (submits) {
            documentRepository.save(new ServiceDocument(offering.getId(), Base64Image.decode(dto.document())
                    .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture"))));
        }
        offeringRepository.flush();
        return toDTO(provider);
    }

    /** Pausing keeps all bookings and only stops new ones. */
    @Transactional
    public void setOpen(UUID userId, String typeCode, boolean open) {
        UUID id = offeringRepository.findByProvider_UserIdAndType_Code(userId, typeCode)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found")).getId();
        offeringLock.lock(id).setIsOpen(open);
    }

    @Transactional
    public void setDayOff(UUID userId, LocalDate day, boolean off) {
        ServiceProvider provider = requireProvider(userId);
        if (!off) {
            provider.getDaysOff().remove(day);
            return;
        }
        // Not while a farmer is just taking a time on this day
        offeringRepository.findByProvider_UserId(userId).stream().map(ServiceOffering::getId).sorted()
                .forEach(offeringLock::lock);
        if (bookingRepository.countOn(userId, day, BookingStatus.OPEN) > 0) {
            throw new BusinessRuleException("You have bookings on this day");
        }
        provider.getDaysOff().removeIf(old -> old.isBefore(SlotCalendar.today()));
        provider.getDaysOff().add(day);
    }

    /** An Aadhaar number must not be kept, so only its end is. e-Shram numbers look the same. */
    private static String shortened(String id) {
        String digits = id.replaceAll("[\\s-]", "");
        return digits.matches("\\d{12}") ? "XXXX-" + digits.substring(8) : id;
    }

    private Map<String, WorkPrice> readPrices(String typeCode, List<OfferingRequestDTO.Price> wanted) {
        Map<String, ServiceWork> works = catalog.works();
        Map<String, WorkPrice> prices = new HashMap<>();
        for (OfferingRequestDTO.Price p : wanted) {
            ServiceWork work = works.get(p.workCode());
            if (work == null || !work.getTypeCode().equals(typeCode)) {
                throw new ResourceNotFoundException("Work not found");
            }
            if (p.minQuantity() != null && p.maxQuantity() != null && p.minQuantity().compareTo(p.maxQuantity()) > 0) {
                throw new BusinessRuleException("The smallest quantity is larger than the largest");
            }
            boolean transport = work.getUnit() == PriceUnit.KM;
            if (transport && p.maxLoad() == null) throw new BusinessRuleException("Please enter the largest load");
            prices.put(p.workCode(), new WorkPrice(scaled(p.price()), scaled(p.minQuantity()), scaled(p.maxQuantity()),
                    transport ? scaled(p.minCharge()) : null, transport ? scaled(p.maxLoad()) : null));
        }
        return prices;
    }

    /** As the database has it, so that what did not change is not written again. */
    private static BigDecimal scaled(BigDecimal value) {
        return value == null ? null : value.setScale(2);
    }

    private static Set<WeeklySlot> readSlots(List<OfferingRequestDTO.Slot> wanted) {
        Set<WeeklySlot> slots = new HashSet<>();
        for (OfferingRequestDTO.Slot s : wanted) {
            boolean clashes = slots.stream().anyMatch(o -> o.weekday().equals(s.weekday()) && o.overlaps(s.start(), s.end()));
            if (!s.end().isAfter(s.start()) || clashes) throw new BusinessRuleException("The times overlap");
            slots.add(new WeeklySlot(s.weekday(), s.start(), s.end()));
        }
        return slots;
    }

    private ServiceProvider requireProvider(UUID userId) {
        return providerRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("Please save your service profile first"));
    }

    private User requireUser(UUID userId) {
        return userRepository.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private MyServicesDTO toDTO(ServiceProvider p) {
        Pincode base = p.getBase();
        Map<String, ServiceWork> works = catalog.works();
        LocalDate today = SlotCalendar.today();
        return new MyServicesDTO(true, p.getName(), p.getPhone(), p.getAbout(), base.getPincode(), base.getPlace(),
                base.getDistrict(), p.getRadiusKm(),
                p.getDaysOff().stream().filter(day -> !day.isBefore(today)).sorted().toList(),
                offeringRepository.findByProvider_UserId(p.getUserId()).stream()
                        .sorted(Comparator.comparing(o -> o.getType().getPosition()))
                        .map(o -> new MyServicesDTO.Offering(o.getId(), o.getType().getCode(), o.getType().getName().text(),
                                o.getStatus(), o.getStatusNote(), o.getLicenceNumber(), o.getMachines(), o.getIsOpen(),
                                o.getRating(), o.getRatingCount(), o.getJobsDone(), ServiceCatalog.pricesOf(o, works),
                                o.getSlots().stream()
                                        .sorted(Comparator.comparing(WeeklySlot::weekday).thenComparing(WeeklySlot::startTime))
                                        .map(s -> new MyServicesDTO.Slot(s.weekday(), s.startTime(), s.endTime())).toList()))
                        .toList());
    }
}
