package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.market.dto.AdminOverviewDTO;
import com.farmabook.farmAbook.market.dto.CropSalesDTO;
import com.farmabook.farmAbook.market.dto.DisputeDTO;
import com.farmabook.farmAbook.market.dto.InspectionResultDTO;
import com.farmabook.farmAbook.market.dto.InspectionDTO;
import com.farmabook.farmAbook.market.dto.InspectionRequestDTO;
import com.farmabook.farmAbook.market.dto.MonthSalesDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PaymentDTO;
import com.farmabook.farmAbook.market.dto.PayoutDTO;
import com.farmabook.farmAbook.market.dto.RegionDemandDTO;
import com.farmabook.farmAbook.market.dto.VerificationDTO;
import com.farmabook.farmAbook.market.entity.MarketInspection;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.entity.MarketVerification;
import com.farmabook.farmAbook.market.enums.DisputeStatus;
import com.farmabook.farmAbook.market.enums.InspectionStatus;
import com.farmabook.farmAbook.market.enums.ListingFileKind;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.enums.PaymentStatus;
import com.farmabook.farmAbook.market.enums.PayoutKind;
import com.farmabook.farmAbook.market.enums.PayoutStatus;
import com.farmabook.farmAbook.market.enums.VerificationStatus;
import com.farmabook.farmAbook.market.repository.MarketDisputeRepository;
import com.farmabook.farmAbook.market.repository.MarketInspectionRepository;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;
import com.farmabook.farmAbook.market.repository.MarketPaymentRepository;
import com.farmabook.farmAbook.market.repository.MarketPayoutRepository;
import com.farmabook.farmAbook.market.repository.MarketProfileRepository;
import com.farmabook.farmAbook.market.repository.MarketVerificationRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Decisions and figures for admins. */
@Service
public class MarketAdminService {

    private static final Pageable FIRST_50 = PageRequest.of(0, 50);

    private final MarketProfileRepository profileRepository;
    private final MarketVerificationRepository verificationRepository;
    private final MarketListingRepository listingRepository;
    private final MarketOrderRepository orderRepository;
    private final MarketPaymentRepository paymentRepository;
    private final MarketPayoutRepository payoutRepository;
    private final MarketDisputeRepository disputeRepository;
    private final MarketInspectionRepository inspectionRepository;
    private final CropMetaDataRepository cropRepository;
    private final CropNameService cropNameService;
    private final MarketProfileService profileService;
    private final ListingService listingService;
    private final ListingMapper listingMapper;
    private final MarketNotificationService notifications;

    public MarketAdminService(MarketProfileRepository profileRepository,
                              MarketVerificationRepository verificationRepository,
                              MarketListingRepository listingRepository, MarketOrderRepository orderRepository,
                              MarketPaymentRepository paymentRepository, MarketPayoutRepository payoutRepository,
                              MarketDisputeRepository disputeRepository,
                              MarketInspectionRepository inspectionRepository, CropMetaDataRepository cropRepository,
                              CropNameService cropNameService, MarketProfileService profileService,
                              ListingService listingService, ListingMapper listingMapper,
                              MarketNotificationService notifications) {
        this.profileRepository = profileRepository;
        this.verificationRepository = verificationRepository;
        this.listingRepository = listingRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.payoutRepository = payoutRepository;
        this.disputeRepository = disputeRepository;
        this.inspectionRepository = inspectionRepository;
        this.cropRepository = cropRepository;
        this.cropNameService = cropNameService;
        this.profileService = profileService;
        this.listingService = listingService;
        this.listingMapper = listingMapper;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminOverviewDTO getOverview() {
        var topCrops = orderRepository.findTopCrops();
        Map<UUID, CropMetaData> crops = cropRepository
                .findAllById(topCrops.stream().map(MarketOrderRepository.CropSales::getCropId).toList())
                .stream().collect(Collectors.toMap(CropMetaData::getId, crop -> crop));
        LocalDateTime elevenMonthsAgo = YearMonth.now().minusMonths(11).atDay(1).atStartOfDay();
        return new AdminOverviewDTO(
                verificationRepository.count(),
                paymentRepository.countByStatus(PaymentStatus.SUBMITTED),
                payoutRepository.countByStatus(PayoutStatus.DUE),
                disputeRepository.countByStatus(DisputeStatus.OPEN),
                listingRepository.countByInspectionStatus(InspectionStatus.REQUESTED),
                listingRepository.countByStatusAndQuantityGreaterThan(ListingStatus.ACTIVE, BigDecimal.ZERO),
                orderRepository.countByStatusNotIn(
                        List.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REFUNDED)),
                paymentRepository.sumByStatus(PaymentStatus.HELD),
                payoutRepository.sumByKind(PayoutKind.FARMER),
                topCrops.stream().map(row -> {
                    CropMetaData crop = crops.get(row.getCropId());
                    return new CropSalesDTO(crop.getCropName(), cropNameService.displayName(crop, null),
                            row.getQuantity(), row.getAmount(),
                            row.getAmount().divide(row.getQuantity(), 0, RoundingMode.HALF_UP));
                }).toList(),
                orderRepository.findTopRegions().stream().map(row -> new RegionDemandDTO(row.getDistrict(),
                        row.getState(), row.getOrders(), row.getQuantity())).toList(),
                orderRepository.findMonths(elevenMonthsAgo).stream()
                        .map(row -> new MonthSalesDTO(row.getMonth(), row.getOrders(), row.getAmount())).toList());
    }

    @Transactional(readOnly = true)
    public List<VerificationDTO> getVerifications() {
        return verificationRepository.findAllByOrderBySubmittedAtAsc(PageRequest.of(0, 20)).stream().map(v -> {
            MarketProfile p = requireProfile(v.getUserId());
            return new VerificationDTO(p.getUserId(), p.getDisplayName(), profileService.phoneOf(p), p.getBuyerType(),
                    p.getAddress(), v.getDocumentType(), Base64Image.encode(v.getDocument()), v.getSubmittedAt());
        }).toList();
    }

    /** Without a note the person is verified. The document is deleted either way. */
    @Transactional
    public void decideVerification(UUID userId, String rejectionNote) {
        MarketVerification verification = verificationRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found"));
        MarketProfile profile = requireProfile(userId);
        boolean verified = rejectionNote == null;
        profile.setVerificationStatus(verified ? VerificationStatus.VERIFIED : VerificationStatus.REJECTED);
        profile.setVerificationNote(rejectionNote);
        verificationRepository.delete(verification);
        notifications.aboutProfile(userId,
                verified ? NotificationType.VERIFIED : NotificationType.VERIFICATION_REJECTED);
    }

    @Transactional(readOnly = true)
    public List<PaymentDTO> getPayments() {
        return paymentRepository.findByStatusOrderBySubmittedAtAsc(PaymentStatus.SUBMITTED, FIRST_50)
                .stream().map(PaymentDTO::of).toList();
    }

    @Transactional(readOnly = true)
    public List<PayoutDTO> getPayouts() {
        return payoutRepository.findByStatusOrderByCreatedAtAsc(PayoutStatus.DUE, FIRST_50)
                .stream().map(PayoutDTO::of).toList();
    }

    @Transactional(readOnly = true)
    public List<DisputeDTO> getDisputes() {
        return disputeRepository.findByStatusOrderByCreatedAtAsc(DisputeStatus.OPEN, FIRST_50)
                .stream().map(DisputeDTO::of).toList();
    }

    @Transactional(readOnly = true)
    public List<InspectionRequestDTO> getInspections() {
        return listingRepository.findByInspectionStatusOrderByUpdatedAtAsc(InspectionStatus.REQUESTED, FIRST_50)
                .stream().map(l -> new InspectionRequestDTO(listingMapper.toDTO(l), l.getVillage().getNameEn(),
                        profileService.phoneOf(l.getSeller()))).toList();
    }

    @Transactional
    public void saveInspection(UUID userId, UUID listingId, InspectionResultDTO dto) {
        MarketListing listing = listingRepository.lockAll(List.of(listingId)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (listing.getSeller().getUserId().equals(userId)) {
            throw new BusinessRuleException("You cannot inspect your own crop");
        }
        if (listing.getInspectionStatus() != InspectionStatus.REQUESTED) {
            throw new BusinessRuleException("No inspection is requested for this listing");
        }
        listing.setInspectionStatus(dto.passed() ? InspectionStatus.PASSED : InspectionStatus.FAILED);
        listing.setInspectionNote(dto.note().trim());
        listing.setInspectedAt(LocalDateTime.now());
        MarketInspection inspection = new MarketInspection();
        inspection.setListing(listing);
        inspection.setInspectorId(userId);
        inspection.setInspectorName(profileService.nameOf(userId));
        inspection.setPassed(dto.passed());
        inspection.setNote(listing.getInspectionNote());
        inspection.setVariety(listing.getVariety());
        inspection.setGrade(listing.getGrade());
        inspection.setQuantity(listing.getQuantity());
        inspection.setInspectedAt(listing.getInspectedAt());
        if (dto.image() != null) {
            inspection.setFileId(
                    listingService.saveFile(listingId, ListingFileKind.INSPECTION_REPORT, dto.image()).id());
        }
        inspectionRepository.save(inspection);
        notifications.aboutListing(listing.getSeller().getUserId(), NotificationType.INSPECTION_DONE, listing, null, null);
    }

    /** Finished inspections, newest first. Without an inspector those of all. */
    @Transactional(readOnly = true)
    public PageDTO<InspectionDTO> getFinishedInspections(UUID inspectorId, Boolean passed, int page) {
        return PageDTO.of(inspectionRepository.findDone(inspectorId, passed, PageRequest.of(page, 20)), i -> {
            MarketListing l = i.getListing();
            return new InspectionDTO(i.getId(), l.getId(), l.getCrop().getCropName(),
                    cropNameService.displayName(l.getCrop(), l.getState()), i.getVariety(), i.getGrade(),
                    i.getQuantity(), l.getVillage().getNameEn(), l.getDistrict().getNameEn(), l.getState().getNameEn(),
                    l.getSeller().getDisplayName(), i.isPassed(), i.getNote(), i.getFileId(), i.getInspectorName(),
                    i.getInspectedAt());
        });
    }

    private MarketProfile requireProfile(UUID userId) {
        return profileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Market profile not found"));
    }
}
