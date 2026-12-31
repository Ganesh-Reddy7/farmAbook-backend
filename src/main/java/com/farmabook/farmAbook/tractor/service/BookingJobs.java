package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.PriceUnit;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.entity.TractorSchedule;
import com.farmabook.farmAbook.tractor.enums.AreaUnit;
import com.farmabook.farmAbook.tractor.enums.ClientType;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorClientRepository;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The jobs that come from booked tractor work. The booking decides: a job is planned when it is accepted and then
 * follows its steps. Providers without tractors in this module have no jobs.
 */
@Service
public class BookingJobs {

    /** The service whose bookings become jobs. */
    public static final String SERVICE = "TRACTOR";

    private final TractorScheduleRepository scheduleRepository;
    private final TractorRepository tractorRepository;
    private final TractorEquipmentRepository equipmentRepository;
    private final TractorClientRepository clientRepository;
    private final TractorActivityRepository activityRepository;
    private final FarmerRepository farmerRepository;
    private final TractorFuelService fuelService;
    private final BookingQueryService bookingQueryService;
    private final MachineRents machineRents;

    public BookingJobs(TractorScheduleRepository scheduleRepository, TractorRepository tractorRepository,
                       TractorEquipmentRepository equipmentRepository, TractorClientRepository clientRepository,
                       TractorActivityRepository activityRepository, FarmerRepository farmerRepository,
                       TractorFuelService fuelService, BookingQueryService bookingQueryService,
                       MachineRents machineRents) {
        this.scheduleRepository = scheduleRepository;
        this.tractorRepository = tractorRepository;
        this.equipmentRepository = equipmentRepository;
        this.clientRepository = clientRepository;
        this.activityRepository = activityRepository;
        this.farmerRepository = farmerRepository;
        this.fuelService = fuelService;
        this.bookingQueryService = bookingQueryService;
        this.machineRents = machineRents;
    }

    /** Must run in the transaction of the booking. */
    public void follow(ServiceBooking booking, ServiceEventType step) {
        if (!booking.getOffering().getType().getCode().equals(SERVICE)) return;
        switch (step) {
            case ACCEPTED -> farmerRepository.findByUser_UserId(booking.providerId()).ifPresent(f -> plan(f, booking));
            case STARTED -> move(booking, TractorScheduleStatus.IN_PROGRESS);
            case COMPLETED -> move(booking, TractorScheduleStatus.COMPLETED);
            // A moved booking gets its job back when the new time is accepted
            case MOVED, CANCELLED, EXPIRED -> move(booking, TractorScheduleStatus.CANCELLED);
            case PAID -> activityRepository.findByBookingId(booking.getId())
                    .ifPresent(activity -> activity.setAmountPaid(activity.getAmountEarned()));
            default -> { }
        }
    }

    private void move(ServiceBooking booking, TractorScheduleStatus status) {
        scheduleRepository.findByBookingId(booking.getId())
                .filter(job -> job.getStatus().isUnfinished())
                .ifPresent(job -> job.moveTo(status, LocalDateTime.now()));
    }

    private void plan(Farmer farmer, ServiceBooking booking) {
        List<Tractor> tractors = tractorRepository.findByFarmerId(farmer.getId()).stream().filter(Tractor::isActive).toList();
        if (tractors.isEmpty()) return;
        TractorSchedule job = scheduleRepository.findByBookingId(booking.getId()).orElseGet(TractorSchedule::new);
        // Not the own job, which can still have the time from before the booking was moved
        List<Long> busy = new ArrayList<>(scheduleRepository.findBusyTractors(farmer.getId(), booking.getId(),
                booking.getDay().atStartOfDay(), booking.getDay().plusDays(1).atStartOfDay()).stream()
                .filter(p -> p.getStart().isBefore(booking.getDay().atTime(booking.getEndTime()))
                        && TractorTimes.endOf(p.getStart(), p.getAcres()).isAfter(booking.begins()))
                .map(TractorScheduleRepository.Planned::getTractorId).toList());
        machineRents.find(List.of(booking.providerId()), booking.getDay(), booking.getDay())
                .forEach(rent -> busy.add(rent.getTractorId()));
        Tractor tractor = tractors.stream().filter(t -> !busy.contains(t.getId())).findFirst().orElse(tractors.get(0));
        EquipmentType type = equipmentType(booking.getWork().getCode());
        TractorEquipment equipment = equipmentRepository
                .findByFarmer_IdAndIsActiveTrueOrderByCreatedAt(farmer.getId()).stream()
                .filter(e -> e.getType() == type).findFirst().orElse(null);

        job.setBookingId(booking.getId());
        job.setFarmerId(farmer.getId());
        job.setTractorId(tractor.getId());
        job.setEquipment(equipment);
        setClient(job, farmer, booking);
        job.setJobType(booking.getWork().getName().text());
        job.setScheduleDateTime(booking.begins());
        job.setNotes(booking.getBookingNo() + " · " + booking.getPlace());

        // Work by the hour has no area
        BigDecimal acres = booking.getWork().getUnit() == PriceUnit.ACRE ? booking.getQuantity() : BigDecimal.ZERO;
        job.setArea(acres);
        job.setAreaUnit(AreaUnit.ACRE);
        job.setAreaInAcres(acres);
        job.setExpectedJobCost(booking.getAmount());
        BigDecimal litres = acres.signum() == 0 ? null
                : fuelService.expectedLitres(farmer.getId(), tractor.getId(), type, acres);
        job.setExpectedFuelLitres(litres);
        job.setExpectedFuelCost(litres == null ? null : litres.multiply(fuelService.priceFor(farmer.getId()).perLitre())
                .setScale(2, RoundingMode.HALF_UP));

        job.setStatus(TractorScheduleStatus.PENDING);
        job.setWorkedSeconds(0);
        job.setClockStartedAt(null);
        scheduleRepository.save(job);
    }

    /** A saved client with this phone number, otherwise the one for all others with the name of the farmer. */
    private void setClient(TractorSchedule job, Farmer farmer, ServiceBooking booking) {
        List<TractorClient> clients = clientRepository.findByFarmerId(farmer.getId());
        TractorClient known = clients.stream()
                .filter(c -> c.getClientType() == ClientType.NORMAL && booking.getFarmerPhone().equals(c.getPhone()))
                .findFirst().orElse(null);
        TractorClient client = known != null ? known : clients.stream()
                .filter(c -> c.getClientType() == ClientType.OTHERS).findFirst().orElse(null);
        String name = known != null ? known.getName() : booking.getFarmerName();
        job.setClientId(client == null ? null : client.getId());
        job.setClientDisplayName(name.length() > 100 ? name.substring(0, 100) : name);
    }

    /** The code of the work ends with the type. */
    static EquipmentType equipmentType(String workCode) {
        return EquipmentType.valueOf(workCode.substring(SERVICE.length() + 1));
    }

    /** Marks a new return as that of a booking, which can have only one. What was paid there is paid here too. */
    void link(TractorActivity activity, UUID bookingId) {
        if (bookingId == null) return;
        scheduleRepository.findByBookingId(bookingId)
                .filter(job -> job.getFarmerId().equals(activity.getFarmer().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (activityRepository.findByBookingId(bookingId).isPresent()) {
            throw new BusinessRuleException("This booking is already in your returns");
        }
        activity.setBookingId(bookingId);
        if (bookingQueryService.isPaid(bookingId)) activity.setAmountPaid(activity.getAmountEarned());
    }
}
