package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.cultivation.dto.InvestmentSplitRequestDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.InvestmentCreateRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentWithWorkersRequestDTO;
import com.farmabook.farmAbook.cultivation.dto.WorkerInputDTO;
import com.farmabook.farmAbook.cultivation.dto.YearlyInvestmentSummaryDTO;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.entity.Worker;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.cultivation.repository.WorkerRepository;
import com.farmabook.farmAbook.exchange.service.DealQueryService;
import com.farmabook.farmAbook.livestock.service.RequestQueryService;
import com.farmabook.farmAbook.shop.service.ShopOrderQueryService;
import com.farmabook.farmAbook.storage.service.StorageBookingQueryService;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InvestmentService {

    @Autowired private InvestmentRepository investmentRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private ParcelCropCycleRepository parcelCropCycleRepository;
    @Autowired private CropCycleTotalsService cropCycleTotalsService;
    @Autowired private CropNameService cropNameService;
    @Autowired private BookingQueryService bookingQueryService;
    @Autowired private DealQueryService dealQueryService;
    @Autowired private StorageBookingQueryService storageBookingQueryService;
    @Autowired private ShopOrderQueryService shopOrderQueryService;
    @Autowired private RequestQueryService livestockRequestQueryService;

    // ---- Create investment without workers ----
    @Transactional
    public InvestmentDTO createInvestment(UUID userId, Double amount, InvestmentCreateRequestDTO dto) {
        Farmer farmer = getOwnedFarmer(userId);
        ParcelCropCycle cycle = getOwnedCycle(farmer, dto.getCycleId());
        if (dto.getBookingId() != null) requireNewCost(userId, dto.getBookingId());
        if (dto.getDealId() != null) requireNewRent(userId, dto.getDealId());
        if (dto.getStorageBookingId() != null) requireNewStorage(userId, dto.getStorageBookingId());
        if (dto.getShopOrderId() != null) requireNewPurchase(userId, dto.getShopOrderId());
        if (dto.getLivestockRequestId() != null) requireNewAnimal(userId, dto.getLivestockRequestId());

        Investment investment = new Investment();
        investment.setBookingId(dto.getBookingId());
        investment.setDealId(dto.getDealId());
        investment.setStorageBookingId(dto.getStorageBookingId());
        investment.setShopOrderId(dto.getShopOrderId());
        investment.setLivestockRequestId(dto.getLivestockRequestId());
        investment.setAmount(amount);
        investment.setRemainingAmount(dto.isPaid() ? 0.0 : amount);
        investment.setDescription(dto.getDescription());
        investment.setFarmer(farmer);
        investment.setCropCycle(cycle);
        if (dto.getDate() != null && !dto.getDate().isBlank()) {
            investment.setDate(LocalDate.parse(dto.getDate()));
        }

        Investment saved = investmentRepository.save(investment);
        cropCycleTotalsService.recalculate(cycle);

        return mapToDTO(saved);
    }

    // ---- One cost for several crops becomes one investment per crop ----
    @Transactional
    public List<InvestmentDTO> createSplitInvestment(UUID userId, InvestmentSplitRequestDTO dto) {
        Farmer farmer = getOwnedFarmer(userId);
        if (dto.shares().stream().map(InvestmentSplitRequestDTO.Share::cycleId).distinct().count() < dto.shares().size()) {
            throw new BusinessRuleException("Each crop can be chosen only once");
        }
        if (dto.bookingId() != null) requireNewCost(userId, dto.bookingId());
        if (dto.dealId() != null) requireNewRent(userId, dto.dealId());
        if (dto.storageBookingId() != null) requireNewStorage(userId, dto.storageBookingId());
        if (dto.shopOrderId() != null) requireNewPurchase(userId, dto.shopOrderId());
        if (dto.livestockRequestId() != null) requireNewAnimal(userId, dto.livestockRequestId());

        List<InvestmentDTO> created = new ArrayList<>();
        for (InvestmentSplitRequestDTO.Share share : dto.shares()) {
            ParcelCropCycle cycle = getOwnedCycle(farmer, share.cycleId());
            double amount = share.amount().doubleValue();

            Investment investment = new Investment();
            investment.setBookingId(dto.bookingId());
            investment.setDealId(dto.dealId());
            investment.setStorageBookingId(dto.storageBookingId());
            investment.setShopOrderId(dto.shopOrderId());
            investment.setLivestockRequestId(dto.livestockRequestId());
            investment.setAmount(amount);
            investment.setRemainingAmount(dto.paid() ? 0.0 : amount);
            investment.setDescription(dto.description());
            investment.setDate(dto.date());
            investment.setFarmer(farmer);
            investment.setCropCycle(cycle);
            created.add(mapToDTO(investmentRepository.save(investment)));
            cropCycleTotalsService.recalculate(cycle);
        }
        return created;
    }

    // ---- Create investment with workers — amount is derived from the sum of worker wages ----
    @Transactional
    public InvestmentDTO createInvestmentWithWorkers(UUID userId, InvestmentWithWorkersRequestDTO dto) {
        Farmer farmer = getOwnedFarmer(userId);
        ParcelCropCycle cycle = getOwnedCycle(farmer, dto.getCycleId());

        Investment investment = new Investment();
        investment.setDescription(dto.getDescription());
        investment.setFarmer(farmer);
        investment.setCropCycle(cycle);
        if (dto.getDate() != null && !dto.getDate().isBlank()) {
            investment.setDate(LocalDate.parse(dto.getDate()));
        }

        Double totalWages = dto.getWorkers().stream()
                .map(WorkerInputDTO::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        investment.setAmount(totalWages);
        investment.setRemainingAmount(totalWages);

        Investment saved = investmentRepository.save(investment);

        for (WorkerInputDTO w : dto.getWorkers()) {
            Worker worker = new Worker();
            worker.setName(w.getName());
            worker.setRole(w.getRole());
            worker.setWage(w.getWage());
            worker.setPaymentDone(false);
            worker.setInvestment(saved);
            workerRepository.save(worker);
        }

        cropCycleTotalsService.recalculate(cycle);
        return mapToDTO(saved);
    }

    // ---- Get all investments for the logged-in farmer ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getMyInvestments(UUID userId) {
        Farmer farmer = getOwnedFarmer(userId);
        return investmentRepository.findByFarmer_FarmerIdAndIsActiveTrue(farmer.getFarmerId())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Get one investment — ownership enforced ----
    @Transactional(readOnly = true)
    public InvestmentDTO getInvestmentById(UUID userId, UUID investmentId) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment inv = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new RuntimeException("Investment not found"));

        if (!inv.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to view this investment");
        }
        return mapToDTO(inv);
    }

    // ---- The cost of a booked service: one investment per crop, none when it was not added ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsOfBooking(UUID userId, UUID bookingId) {
        return investmentRepository.findByBookingIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(bookingId, userId)
                .stream().map(this::mapToDTO).toList();
    }

    // ---- The same for a rent paid in Rent & Buy ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsOfDeal(UUID userId, UUID dealId) {
        return investmentRepository.findByDealIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(dealId, userId)
                .stream().map(this::mapToDTO).toList();
    }

    // ---- The same for a storage ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsOfStorage(UUID userId, UUID bookingId) {
        return investmentRepository.findByStorageBookingIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(bookingId, userId)
                .stream().map(this::mapToDTO).toList();
    }

    // ---- The same for an order of a shop ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsOfShopOrder(UUID userId, UUID orderId) {
        return investmentRepository.findByShopOrderIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(orderId, userId)
                .stream().map(this::mapToDTO).toList();
    }

    // ---- The same for an animal bought in Livestock ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsOfLivestock(UUID userId, UUID requestId) {
        return investmentRepository.findByLivestockRequestIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(requestId, userId)
                .stream().map(this::mapToDTO).toList();
    }

    // ---- Soft-delete ----
    @Transactional
    public void deleteInvestment(UUID userId, UUID investmentId) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment inv = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new RuntimeException("Investment not found"));

        if (!inv.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to delete this investment");
        }

        if (!Boolean.TRUE.equals(inv.getIsActive())) return; // idempotent

        inv.setIsActive(false);
        investmentRepository.save(inv);
        cropCycleTotalsService.recalculate(inv.getCropCycle());
    }

    // ---- Mark a whole investment as paid or unpaid, including the wages of its workers ----
    @Transactional
    public InvestmentDTO updatePaymentStatus(UUID userId, UUID investmentId, boolean paymentDone) {
        Farmer farmer = getOwnedFarmer(userId);
        Investment inv = investmentRepository.findByInvestmentId(investmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Investment not found"));
        if (!inv.getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to modify this investment");
        }
        if (!Boolean.TRUE.equals(inv.getIsActive())) {
            throw new ResourceNotFoundException("Investment not found");
        }

        List<Worker> workers = workerRepository.findByInvestment_InvestmentId(investmentId);
        workers.forEach(worker -> worker.setPaymentDone(paymentDone));
        workerRepository.saveAll(workers);

        // With workers, the unpaid amount is always the sum of their unpaid wages (see WorkerService)
        double unpaid = workers.isEmpty()
                ? Objects.requireNonNullElse(inv.getAmount(), 0.0)
                : workers.stream().map(Worker::getWage).filter(Objects::nonNull).mapToDouble(Double::doubleValue).sum();
        inv.setRemainingAmount(paymentDone ? 0.0 : unpaid);
        Investment saved = investmentRepository.save(inv);
        cropCycleTotalsService.recalculate(inv.getCropCycle());
        return mapToDTO(saved);
    }

    // ---- Investments in a financial year (April 1 – March 31), for the logged-in farmer ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getMyInvestmentsByFinancialYear(UUID userId, int year) {
        Farmer farmer = getOwnedFarmer(userId);
        FinancialYear fy = new FinancialYear(year);
        return investmentRepository.findByFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(farmer.getFarmerId(), fy.start(), fy.end())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Yearly summary across a range of years ----
    @Transactional(readOnly = true)
    public List<YearlyInvestmentSummaryDTO> getYearlySummary(UUID userId, int startYear, int endYear) {
        Farmer farmer = getOwnedFarmer(userId);
        List<YearlyInvestmentSummaryDTO> summaries = new ArrayList<>();
        for (int year = startYear; year <= endYear; year++) {
            FinancialYear fy = new FinancialYear(year);
            Double total = investmentRepository
                    .findByFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(
                            farmer.getFarmerId(), fy.start(), fy.end())
                    .stream()
                    .map(Investment::getAmount)
                    .filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue)
                    .sum();

            summaries.add(new YearlyInvestmentSummaryDTO(year, total));
        }
        return summaries;
    }

    // ---- Investments for a specific crop cycle ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsByCycle(UUID userId, UUID cycleId) {
        Farmer farmer = getOwnedFarmer(userId);
        getOwnedCycle(farmer, cycleId); // validates ownership, throws if not theirs
        return investmentRepository.findByCropCycle_CycleIdAndIsActiveTrue(cycleId)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ---- Investments for a cycle within a financial year ----
    @Transactional(readOnly = true)
    public List<InvestmentDTO> getInvestmentsByCycleAndYear(UUID userId, UUID cycleId, int year) {
        Farmer farmer = getOwnedFarmer(userId);
        getOwnedCycle(farmer, cycleId);
        FinancialYear fy = new FinancialYear(year);
        return investmentRepository
                .findByCropCycle_CycleIdAndFarmer_FarmerIdAndDateBetweenAndIsActiveTrue(cycleId, farmer.getFarmerId(), fy.start(), fy.end())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ------------------ HELPERS ------------------ //

    /** The cost of a booking counts once, and only when the work is done. */
    private void requireNewCost(UUID userId, UUID bookingId) {
        if (!bookingQueryService.isDoneFor(userId, bookingId)) {
            throw new BusinessRuleException("This work is not finished yet");
        }
        if (!investmentRepository.findByBookingIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(bookingId, userId).isEmpty()) {
            throw new BusinessRuleException("This booking is already in your investments");
        }
    }

    /** A rent counts once, and only when the thing was given back. */
    private void requireNewRent(UUID userId, UUID dealId) {
        if (!dealQueryService.isRentDoneFor(userId, dealId)) {
            throw new BusinessRuleException("This rent is not finished yet");
        }
        if (!investmentRepository.findByDealIdAndFarmer_User_UserIdAndIsActiveTrueOrderById(dealId, userId).isEmpty()) {
            throw new BusinessRuleException("This rent is already in your investments");
        }
    }

    /** The cost of a storage counts once, and only when everything was taken out. */
    private void requireNewStorage(UUID userId, UUID bookingId) {
        if (!storageBookingQueryService.isDoneFor(userId, bookingId)) {
            throw new BusinessRuleException("This booking is not finished yet");
        }
        if (!getInvestmentsOfStorage(userId, bookingId).isEmpty()) {
            throw new BusinessRuleException("This booking is already in your investments");
        }
    }

    /** What was bought in a shop counts once, and only when the farmer has it. */
    private void requireNewPurchase(UUID userId, UUID orderId) {
        if (!shopOrderQueryService.isDoneFor(userId, orderId)) {
            throw new BusinessRuleException("This order is not finished yet");
        }
        if (!getInvestmentsOfShopOrder(userId, orderId).isEmpty()) {
            throw new BusinessRuleException("This order is already in your investments");
        }
    }

    /** A bought animal counts once, and only when the seller noted the sale. */
    private void requireNewAnimal(UUID userId, UUID requestId) {
        if (!livestockRequestQueryService.isBoughtBy(userId, requestId)) {
            throw new BusinessRuleException("This animal was not sold to you yet");
        }
        if (!getInvestmentsOfLivestock(userId, requestId).isEmpty()) {
            throw new BusinessRuleException("This animal is already in your investments");
        }
    }

    private Farmer getOwnedFarmer(UUID userId) {
        return farmerRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Farmer profile not found for user " + userId));
    }

    private ParcelCropCycle getOwnedCycle(Farmer farmer, UUID cycleId) {
        ParcelCropCycle cycle = parcelCropCycleRepository.findByCycleId(cycleId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid crop cycle id"));

        if (!cycle.getParcel().getFarmer().getFarmerId().equals(farmer.getFarmerId())) {
            throw new AccessDeniedException("You do not have permission to use this crop cycle");
        }
        return cycle;
    }

    @Transactional
    public void recalculateRemainingAmount(Investment investment) {

        Double totalPaid = investment.getWorkers().stream()
                .filter(Worker::isPaymentDone)
                .map(Worker::getWage)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum();

        Double amount = investment.getAmount() != null
                ? investment.getAmount().doubleValue()
                : 0.0;

        investment.setRemainingAmount(amount - totalPaid);

        investmentRepository.save(investment);
    }

    private InvestmentDTO mapToDTO(Investment inv) {
        InvestmentDTO dto = new InvestmentDTO();
        dto.setInvestmentId(inv.getInvestmentId());
        dto.setAmount(inv.getAmount());
        dto.setRemainingAmount(inv.getRemainingAmount());
        dto.setDescription(inv.getDescription());
        dto.setBookingId(inv.getBookingId());
        dto.setDealId(inv.getDealId());
        dto.setStorageBookingId(inv.getStorageBookingId());
        dto.setShopOrderId(inv.getShopOrderId());
        dto.setLivestockRequestId(inv.getLivestockRequestId());
        dto.setDate(inv.getDate() != null ? inv.getDate().toString() : null);

        ParcelCropCycle cycle = inv.getCropCycle();
        if (cycle != null) {
            dto.setCycleId(cycle.getCycleId());
            dto.setCropName(cycle.getCrop().getCropName());
            dto.setCropDisplayName(cropNameService.displayName(cycle.getCrop(), cycle.getParcel().getState()));
            dto.setYear(cycle.getYear());
            dto.setSeason(cycle.getSeason());
        }
        return dto;
    }
}
