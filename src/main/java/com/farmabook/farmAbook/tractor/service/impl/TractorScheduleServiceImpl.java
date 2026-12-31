package com.farmabook.farmAbook.tractor.service.impl;

import com.farmabook.farmAbook.booking.service.BookingService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.BookingJobDTO;
import com.farmabook.farmAbook.tractor.dto.CreateScheduleRequest;
import com.farmabook.farmAbook.tractor.dto.TractorScheduleResponse;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.entity.TractorSchedule;
import com.farmabook.farmAbook.tractor.enums.ClientType;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorClientRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;
import com.farmabook.farmAbook.tractor.service.MachineRents;
import com.farmabook.farmAbook.tractor.service.TractorFuelService;
import com.farmabook.farmAbook.tractor.service.TractorEquipmentService;
import com.farmabook.farmAbook.tractor.service.TractorScheduleService;

import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
public class TractorScheduleServiceImpl implements TractorScheduleService {

    private final TractorScheduleRepository repository;
    private  final TractorClientRepository clientRepository;
    private final TractorRepository tractorRepository;
    private final TractorFuelService fuelService;
    private final FarmerAccessService farmerAccessService;
    private final TractorEquipmentService equipmentService;
    private final BookingService bookingService;
    private final TractorActivityRepository activityRepository;
    private final MachineRents machineRents;

    @Override
    public void createSchedule(UUID userId, CreateScheduleRequest request) {
        farmerAccessService.requireOwnFarmer(userId, request.getFarmerId());
        if (request.getTractorId() != null) {
            Tractor tractor = tractorRepository.findById(request.getTractorId())
                    .orElseThrow(() -> new EntityNotFoundException("Tractor not found"));
            farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
        }
        TractorEquipment equipment = equipmentService.findUsable(userId, request.getEquipmentId());
        if (request.getScheduleDateTime() != null && machineRents.isAway(userId, request.getTractorId(),
                request.getEquipmentId(), request.getScheduleDateTime().toLocalDate())) {
            throw new BusinessRuleException("It is rented out on this day");
        }

        BigDecimal acres = BigDecimal.valueOf(
                request.getAreaUnit().toAcres(request.getArea().doubleValue())
        );

        BigDecimal expectedJobCost = acres.multiply(request.getRatePerAcre());
        BigDecimal expectedFuelLitres = fuelService.expectedLitres(request.getFarmerId(), request.getTractorId(),
                equipment == null ? null : equipment.getType(), acres);

        TractorClient client = clientRepository.findById(request.getClientId())
                .orElseThrow(() -> new EntityNotFoundException("Client not found"));
        farmerAccessService.requireOwnFarmer(userId, client.getFarmer().getId());

        if (client.getClientType() == ClientType.OTHERS) {
            if (request.getClientDisplayName() == null ||
                    request.getClientDisplayName().isBlank()) {
                throw new IllegalArgumentException(
                        "Client name is required for OTHERS client type"
                );
            }
        }

        TractorSchedule schedule = new TractorSchedule();
        schedule.setTractorId(request.getTractorId());
        schedule.setEquipment(equipment);
        schedule.setFarmerId(request.getFarmerId());
        schedule.setClientId(client.getId());

        if (client.getClientType() == ClientType.OTHERS) {
            schedule.setClientDisplayName(request.getClientDisplayName());
        } else {
            schedule.setClientDisplayName(client.getName());
        }

        schedule.setFieldId(request.getFieldId());
        schedule.setJobType(request.getJobType());
        schedule.setScheduleDateTime(request.getScheduleDateTime());

        schedule.setArea(request.getArea());
        schedule.setAreaUnit(request.getAreaUnit());
        schedule.setAreaInAcres(acres);

        schedule.setExpectedJobCost(expectedJobCost);
        schedule.setExpectedFuelLitres(expectedFuelLitres);
        schedule.setExpectedFuelCost(costOf(expectedFuelLitres, fuelService.priceFor(request.getFarmerId()).perLitre()));

        schedule.setPriorityOrder(request.getPriorityOrder());
        schedule.setNotes(request.getNotes());

        repository.save(schedule);
    }



    @Override
    public List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId) {
        return getSchedulesByFarmer(userId, farmerId, null);
    }

    @Override
    public List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId, TractorScheduleStatus status) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        List<TractorSchedule> schedules;
        if (status != null) {
            schedules = repository.findByFarmerIdAndStatusOrderByScheduleDateTimeAsc(farmerId, status);
        } else {
            schedules = repository.findByFarmerIdOrderByScheduleDateTimeAsc(farmerId);
        }
        BigDecimal dieselPrice = fuelService.priceFor(farmerId).perLitre();
        return schedules.stream()
                .map(s -> mapToResponse(s, dieselPrice))
                .collect(Collectors.toList());
    }

    @Override
    public BookingJobDTO getJobOfBooking(UUID userId, UUID bookingId) {
        Long farmerId = farmerAccessService.requireFarmer(userId).getId();
        return repository.findByBookingId(bookingId).filter(job -> job.getFarmerId().equals(farmerId))
                .map(job -> new BookingJobDTO(mapToResponse(job), activityRepository.findByBookingId(bookingId).isPresent()))
                .orElse(null);
    }

    @Transactional
    public TractorScheduleResponse updateScheduleStatus(UUID userId, Long scheduleId, TractorScheduleStatus status) {

        TractorSchedule schedule = repository.findById(scheduleId).orElseThrow(() -> new EntityNotFoundException("Schedule not found"));
        farmerAccessService.requireOwnFarmer(userId, schedule.getFarmerId());

        TractorScheduleStatus current = schedule.getStatus();
        // The same button pressed twice, or on two phones
        if (status == current && current.isOpen()) return mapToResponse(schedule);
        if (!isAllowed(current, status)) throw new BusinessRuleException("This job has already moved on. Please refresh");

        if (schedule.getBookingId() != null) {
            if (!status.isOpen()) {
                // The farmer who booked has to know the reason, or what was done
                throw new BusinessRuleException("This job belongs to a booking. Please use the booking");
            }
            // BookingJobs then starts the job too
            if (current == TractorScheduleStatus.PENDING) {
                bookingService.start(userId, schedule.getBookingId());
                return mapToResponse(schedule);
            }
        }
        schedule.moveTo(status, LocalDateTime.now());
        TractorSchedule saved = repository.save(schedule);

        return mapToResponse(saved);
    }

    private static boolean isAllowed(TractorScheduleStatus current, TractorScheduleStatus next) {
        return switch (current) {
            case PENDING -> next == TractorScheduleStatus.IN_PROGRESS || next == TractorScheduleStatus.CANCELLED;
            case IN_PROGRESS, PAUSED -> next != TractorScheduleStatus.PENDING;
            case COMPLETED, CANCELLED -> false;
        };
    }

    private static BigDecimal costOf(BigDecimal litres, BigDecimal price) {
        return litres == null ? null : litres.multiply(price).setScale(2, RoundingMode.HALF_UP);
    }

    private TractorScheduleResponse mapToResponse(TractorSchedule s) {
        return mapToResponse(s, fuelService.priceFor(s.getFarmerId()).perLitre());
    }

    private TractorScheduleResponse mapToResponse(TractorSchedule s, BigDecimal dieselPrice) {

        var response = TractorScheduleResponse.builder()
                .id(s.getId())
                .tractorId(s.getTractorId())
                .farmerId(s.getFarmerId())
                .clientId(s.getClientId())
                .clientDisplayName(s.getClientDisplayName())

                .jobType(s.getJobType())
                .scheduleDateTime(s.getScheduleDateTime())
                .status(s.getStatus())
                .priorityOrder(s.getPriorityOrder())

                .area(s.getArea())
                .areaUnit(s.getAreaUnit())
                .areaInAcres(s.getAreaInAcres())

                .expectedJobCost(s.getExpectedJobCost())
                .expectedFuelLitres(s.getExpectedFuelLitres())
                .expectedFuelCost(costOf(s.getExpectedFuelLitres(), dieselPrice))
                .elapsedSeconds(s.elapsedSeconds(LocalDateTime.now()))
                .bookingId(s.getBookingId());
        TractorEquipment equipment = s.getEquipment();
        if (equipment != null) {
            response.equipmentId(equipment.getId())
                    .equipmentType(equipment.getType())
                    .equipmentName(equipment.getName());
        }
        return response.build();
    }
}
