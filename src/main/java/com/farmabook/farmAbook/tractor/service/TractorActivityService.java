package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.ActivityMonthlyDTO;
import com.farmabook.farmAbook.tractor.dto.ActivityTrendRangeResponse;
import com.farmabook.farmAbook.tractor.dto.ActivityYearlyDataDTO;
import com.farmabook.farmAbook.tractor.dto.ClientActivitySummaryDTO;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.enums.PaymentStatus;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorClientRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.ArrayList;
import java.time.Month;
import java.util.Map;
import java.util.Objects;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class TractorActivityService {

    /** Half a paisa: amounts are doubles, so a full payment may differ slightly from the balance. */
    private static final double ROUNDING = 0.005;

    private final TractorActivityRepository activityRepository;
    private final TractorRepository tractorRepository;
    private final FarmerAccessService farmerAccessService;
    private final TractorClientRepository clientRepository;
    private final TractorEquipmentService equipmentService;
    private final TractorFuelService fuelService;
    private final BookingJobs bookingJobs;
    private final MachineOfferService machineOfferService;

    public TractorActivityService(
            TractorActivityRepository activityRepository,
            TractorRepository tractorRepository,
            FarmerAccessService farmerAccessService,
            TractorClientRepository clientRepository,
            TractorEquipmentService equipmentService,
            TractorFuelService fuelService,
            BookingJobs bookingJobs,
            MachineOfferService machineOfferService
    ) {
        this.activityRepository = activityRepository;
        this.tractorRepository = tractorRepository;
        this.farmerAccessService = farmerAccessService;
        this.clientRepository = clientRepository;
        this.equipmentService = equipmentService;
        this.fuelService = fuelService;
        this.bookingJobs = bookingJobs;
        this.machineOfferService = machineOfferService;
    }

    private Tractor getOwnedTractor(UUID userId, Long id) {
        Tractor tractor = tractorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Tractor not found with id " + id));
        farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
        return tractor;
    }

    private TractorClient getOwnedClient(UUID userId, Long id) {
        TractorClient client = clientRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Client not found with id " + id));
        farmerAccessService.requireOwnFarmer(userId, client.getFarmer().getId());
        return client;
    }

    private TractorActivity getOwnedActivity(UUID userId, Long id) {
        TractorActivity activity = activityRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Activity not found with id " + id));
        farmerAccessService.requireOwnFarmer(userId, activity.getFarmer().getId());
        return activity;
    }

    public TractorActivity createActivity(UUID userId, TractorActivityDTO dto) {
        TractorEquipment equipment = equipmentService.findUsable(userId, dto.getEquipmentId());
        if (dto.getTractorId() == null && equipment == null) {
            throw new BusinessRuleException("Choose a tractor or equipment");
        }
        Tractor tractor = dto.getTractorId() == null ? null : getOwnedTractor(userId, dto.getTractorId());

        Farmer farmer = farmerAccessService.requireOwnFarmer(userId, dto.getFarmerId());

        TractorActivity activity = new TractorActivity();
        activity.setTractor(tractor);
        activity.setEquipment(equipment);
        activity.setFarmer(farmer);
        activity.setActivityDate(dto.getActivityDate());
        activity.setStartTime(dto.getStartTime());
        activity.setEndTime(dto.getEndTime());
        activity.setAcresWorked(dto.getAcresWorked());
        activity.setAmountEarned(dto.getAmountEarned());
        activity.setNotes(dto.getNotes());
        fuelService.note(activity, dto.getFuelLitres());

        if (dto.getClientId() != null) {
            TractorClient client = getOwnedClient(userId, dto.getClientId());
            activity.setClient(client);
            activity.setClientName(client.getName());
        } else {
            activity.setClient(null);
            activity.setClientName(dto.getClientName());
        }

        double paid = dto.getAmountPaid() != null ? dto.getAmountPaid() : 0.0;
        activity.setAmountPaid(paid);

        bookingJobs.link(activity, dto.getBookingId());
        machineOfferService.link(activity, userId, dto.getDealId());
        activity.recalculateAmounts();

        return activityRepository.save(activity);
    }

    public TractorActivity addPayment(UUID userId, Long activityId, Double paymentAmount) {
        TractorActivity activity = getOwnedActivity(userId, activityId);

        if (paymentAmount == null || !(paymentAmount > 0)) {
            throw new IllegalArgumentException("Payment amount must be > 0");
        }
        if (paymentAmount > activity.getAmountEarned() - activity.getAmountPaid() + ROUNDING) {
            throw new IllegalArgumentException("Payment is more than the balance");
        }

        double newPaid = activity.getAmountPaid() + paymentAmount;
        double remaining = Math.max(activity.getAmountEarned() - newPaid, 0.0);

        activity.setAmountPaid(newPaid);
        activity.setAmountRemaining(remaining);

        if (newPaid == 0) {
            activity.setPaymentStatus(PaymentStatus.PENDING);
        } else if (remaining > 0) {
            activity.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        } else {
            activity.setPaymentStatus(PaymentStatus.PAID);
        }

        return activityRepository.save(activity);
    }

    /** Sets, changes or clears the equipment, for returns that were saved without it. */
    public void setEquipment(UUID userId, Long activityId, UUID equipmentId) {
        TractorActivity activity = getOwnedActivity(userId, activityId);
        TractorEquipment equipment = equipmentService.findUsable(userId, equipmentId);
        if (activity.getTractor() == null && equipment == null) {
            throw new BusinessRuleException("Choose a tractor or equipment");
        }
        activity.setEquipment(equipment);
        activityRepository.save(activity);
    }

    /** Sets, corrects or clears the diesel of a saved return. */
    public void setFuel(UUID userId, Long activityId, BigDecimal litres) {
        TractorActivity activity = getOwnedActivity(userId, activityId);
        fuelService.note(activity, litres);
        activityRepository.save(activity);
    }

    // ✅ Delete activity
    public void deleteActivity(UUID userId, Long id) {
        getOwnedActivity(userId, id);
        activityRepository.deleteById(id);
    }

    // ✅ Get activities by tractor
    public List<TractorActivityDTO> getActivitiesByTractor(UUID userId, Long tractorId) {
        getOwnedTractor(userId, tractorId);
        return activityRepository.findByTractorId(tractorId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // ✅ Get activities by farmer
    public List<TractorActivityDTO> getActivitiesByFarmer(UUID userId, Long farmerId) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        return activityRepository.findByFarmerId(farmerId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public ClientActivitySummaryDTO getActivitiesByClient(UUID userId, Long clientId) {
        getOwnedClient(userId, clientId);

        List<TractorActivity> activities = activityRepository.findByClientId(clientId);

        List<TractorActivityDTO> activityDTOs = activities.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        // ✅ Total earned (paid)
        double totalEarned = activities.stream()
                .mapToDouble(TractorActivity::getAmountPaid)
                .sum();

        // ✅ Total amount (amountEarned)
        double totalAmountToBeReceived = activities.stream()
                .mapToDouble(TractorActivity::getAmountEarned)
                .sum();

        // ✅ Remaining = amountEarned - amountPaid
        double totalAmountRemaining = activities.stream()
                .mapToDouble(a -> a.getAmountEarned() - a.getAmountPaid())
                .sum();

        // ✅ Total acres
        double totalAcres = activities.stream()
                .mapToDouble(a -> a.getAcresWorked() != null ? a.getAcresWorked() : 0.0)
                .sum();

        // ✅ Status-wise grouping by paymentStatus string
        Map<String, List<TractorActivityDTO>> statusWise =
                activityDTOs.stream()
                        .collect(Collectors.groupingBy(TractorActivityDTO::getPaymentStatus));

        // Build response
        ClientActivitySummaryDTO summary = new ClientActivitySummaryDTO();
        summary.setActivities(activityDTOs);
        summary.setTotalEarned(totalEarned);
        summary.setTotalAmountRemaining(totalAmountRemaining);
        summary.setTotalAmountToBeReceived(totalAmountToBeReceived);
        summary.setTotalAcres(totalAcres);
        summary.setTotalFuelCost(totalFuelCost(activities));
        summary.setStatusWise(statusWise);

        return summary;
    }

    public ActivityTrendRangeResponse getActivityTrendRange(UUID userId, Long farmerId, int startYear, int endYear) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);

        ActivityTrendRangeResponse response = new ActivityTrendRangeResponse();
        response.setFarmerId(farmerId);
        response.setStartYear(startYear);
        response.setEndYear(endYear);
        List<ActivityYearlyDataDTO> yearlyList = new ArrayList<>();
        for (int year = startYear; year <= endYear; year++) {
            FinancialYear fy = new FinancialYear(year);
            List<TractorActivity> activities =
                    activityRepository.findByFarmerIdAndActivityDateBetween(farmerId, fy.start(), fy.end());
            Map<Integer, List<TractorActivity>> grouped =
                    activities.stream().collect(Collectors.groupingBy(a -> a.getActivityDate().getMonthValue()));

            ActivityYearlyDataDTO yearly = new ActivityYearlyDataDTO();
            yearly.setYear(year);

            List<ActivityMonthlyDTO> monthlyList = new ArrayList<>();

            for (int month : FinancialYear.MONTHS) {
                List<TractorActivity> monthList = grouped.getOrDefault(month, List.of());

                double total = monthList.stream()
                        .mapToDouble(a -> a.getAmountEarned() != null ? a.getAmountEarned() : 0.0)
                        .sum();

                double received = monthList.stream()
                        .mapToDouble(a -> a.getAmountPaid() != null ? a.getAmountPaid() : 0.0)
                        .sum();

                double remaining = monthList.stream()
                        .mapToDouble(a -> a.getAmountRemaining() != null ? a.getAmountRemaining() : 0.0)
                        .sum();

                double acres = monthList.stream()
                        .mapToDouble(a -> a.getAcresWorked() != null ? a.getAcresWorked() : 0.0)
                        .sum();

                ActivityMonthlyDTO m = new ActivityMonthlyDTO();
                m.setMonth(Month.of(month).getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
                m.setTotal(total);
                m.setReceived(received);
                m.setRemaining(remaining);
                m.setAcres(acres);

                monthlyList.add(m);
            }

            yearly.setMonthlyActivities(monthlyList);
            yearly.setTotalYearAmount(monthlyList.stream().mapToDouble(ActivityMonthlyDTO::getTotal).sum());
            yearly.setTotalYearReceived(monthlyList.stream().mapToDouble(ActivityMonthlyDTO::getReceived).sum());
            yearly.setTotalYearRemaining(
                    yearly.getTotalYearAmount() - yearly.getTotalYearReceived()
            );
            yearly.setTotalYearAcres(
                    monthlyList.stream().mapToDouble(ActivityMonthlyDTO::getAcres).sum()
            );

            yearlyList.add(yearly);
        }

        response.setYearlyData(yearlyList);
        return response;
    }

    public ClientActivitySummaryDTO getActivitiesByFarmer(UUID userId, Long farmerId, Integer year, Integer month) {
        farmerAccessService.requireOwnFarmer(userId, farmerId);
        // Fetch from DB
        List<TractorActivity> activities;
        if (year != null && month == null) {
            FinancialYear fy = new FinancialYear(year);
            activities = activityRepository.findByFarmerIdAndActivityDateBetween(farmerId, fy.start(), fy.end());
        } else {
            activities = activityRepository.findActivitiesFlexible(farmerId, year, month);
        }

        List<TractorActivityDTO> activityDTOs = activities.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        // Calculations
        double totalEarned = activities.stream()
                .mapToDouble(TractorActivity::getAmountPaid)
                .sum();

        double totalAmountToBeReceived = activities.stream()
                .mapToDouble(TractorActivity::getAmountEarned)
                .sum();

        double totalAmountRemaining = activities.stream()
                .mapToDouble(a -> a.getAmountEarned() - a.getAmountPaid())
                .sum();

        double totalAcres = activities.stream()
                .mapToDouble(a -> a.getAcresWorked() != null ? a.getAcresWorked() : 0.0)
                .sum();

        Map<String, List<TractorActivityDTO>> statusWise =
                activityDTOs.stream()
                        .collect(Collectors.groupingBy(TractorActivityDTO::getPaymentStatus));

        // Build Final Response DTO
        ClientActivitySummaryDTO summary = new ClientActivitySummaryDTO();
        summary.setTotalEarned(totalEarned);
        summary.setTotalAmountToBeReceived(totalAmountToBeReceived);
        summary.setTotalAmountRemaining(totalAmountRemaining);
        summary.setTotalAcres(totalAcres);
        summary.setTotalFuelCost(totalFuelCost(activities));
        summary.setActivities(activityDTOs);
        summary.setStatusWise(statusWise);

        return summary;
    }

    private static BigDecimal totalFuelCost(List<TractorActivity> activities) {
        return activities.stream().map(TractorActivity::getFuelCost).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ✅ Convert Entity → DTO
    public TractorActivityDTO toDTO(TractorActivity activity) {
        TractorActivityDTO dto = new TractorActivityDTO();
        dto.setId(activity.getId());
        dto.setTractorId(activity.getTractor() == null ? null : activity.getTractor().getId());
        dto.setEquipment(activity.getEquipment());
        dto.setFarmerId(activity.getFarmer().getId());
        dto.setActivityDate(activity.getActivityDate());
        dto.setStartTime(activity.getStartTime());
        dto.setEndTime(activity.getEndTime());
        dto.setClientName(activity.getClientName());
        dto.setAcresWorked(activity.getAcresWorked());
        dto.setAmountEarned(activity.getAmountEarned());
        dto.setAmountPaid(activity.getAmountPaid());
        dto.setAmountRemaining(activity.getAmountRemaining());
        dto.setPaymentStatus(activity.getPaymentStatus().name());
        dto.setNotes(activity.getNotes());
        dto.setFuelLitres(activity.getFuelLitres());
        dto.setFuelCost(activity.getFuelCost());
        dto.setBookingId(activity.getBookingId());
        dto.setDealId(activity.getDealId());
        return dto;
    }
}
