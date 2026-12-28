package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.CropMsp;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.catalog.location.repository.VillageRepository;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.market.dto.AvailabilityDTO;
import com.farmabook.farmAbook.market.dto.ImageDTO;
import com.farmabook.farmAbook.market.dto.ListingDTO;
import com.farmabook.farmAbook.market.dto.ListingDetailDTO;
import com.farmabook.farmAbook.market.dto.ListingFileDTO;
import com.farmabook.farmAbook.market.dto.ListingFileRequestDTO;
import com.farmabook.farmAbook.market.dto.ListingRequestDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.RatingDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketListingFile;
import com.farmabook.farmAbook.market.enums.InspectionStatus;
import com.farmabook.farmAbook.market.enums.ListingFileKind;
import com.farmabook.farmAbook.market.enums.ListingSort;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.QualityGrade;
import com.farmabook.farmAbook.market.repository.MarketListingFileRepository;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;
import com.farmabook.farmAbook.market.repository.MarketRatingRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** What farmers put on sale. */
@Service
public class ListingService {

    private static final Map<ListingFileKind, Integer> MAX_FILES =
            Map.of(ListingFileKind.PHOTO, 5, ListingFileKind.CERTIFICATE, 3);
    private static final int PAGE_SIZE = 20;

    private final MarketListingRepository listingRepository;
    private final MarketListingFileRepository fileRepository;
    private final MarketRatingRepository ratingRepository;
    private final MarketProfileService profileService;
    private final PriceSuggestionService priceSuggestionService;
    private final CropMetaDataRepository cropRepository;
    private final VillageRepository villageRepository;
    private final FarmerAccessService farmerAccessService;
    private final CropNameService cropNameService;
    private final ListingMapper mapper;

    public ListingService(MarketListingRepository listingRepository, MarketListingFileRepository fileRepository,
                          MarketRatingRepository ratingRepository, MarketProfileService profileService,
                          PriceSuggestionService priceSuggestionService, CropMetaDataRepository cropRepository,
                          VillageRepository villageRepository, FarmerAccessService farmerAccessService,
                          CropNameService cropNameService, ListingMapper mapper) {
        this.listingRepository = listingRepository;
        this.fileRepository = fileRepository;
        this.ratingRepository = ratingRepository;
        this.profileService = profileService;
        this.priceSuggestionService = priceSuggestionService;
        this.cropRepository = cropRepository;
        this.villageRepository = villageRepository;
        this.farmerAccessService = farmerAccessService;
        this.cropNameService = cropNameService;
        this.mapper = mapper;
    }

    @Transactional
    public ListingDTO create(UUID userId, ListingRequestDTO dto) {
        MarketListing listing = new MarketListing();
        listing.setSeller(profileService.requireSeller(userId));
        listing.setCrop(cropRepository.findById(dto.cropId())
                .orElseThrow(() -> new ResourceNotFoundException("Crop not found")));
        apply(userId, listing, dto);
        return mapper.toDTO(listingRepository.save(listing));
    }

    @Transactional
    public ListingDTO update(UUID userId, UUID listingId, ListingRequestDTO dto) {
        MarketListing listing = lockOwn(userId, listingId);
        if (listing.getStatus() == ListingStatus.CLOSED) {
            throw new BusinessRuleException("This listing is closed");
        }
        if (!listing.getCrop().getId().equals(dto.cropId())) {
            throw new BusinessRuleException("The crop of a listing cannot be changed");
        }
        boolean otherQuality = listing.getGrade() != dto.grade()
                || !Objects.equals(listing.getVariety(), trimmed(dto.variety()));
        apply(userId, listing, dto);
        // An inspection is only true for the quality it looked at
        if (otherQuality && listing.getInspectionStatus() != InspectionStatus.NONE) {
            listing.setInspectionStatus(InspectionStatus.NONE);
            listing.setInspectionNote(null);
            listing.setInspectedAt(null);
            fileRepository.retireReports(listingId);
        }
        return mapper.toDTO(listing);
    }

    private void apply(UUID userId, MarketListing listing, ListingRequestDTO dto) {
        if (dto.minOrderQuantity().compareTo(dto.quantity()) > 0) {
            throw new BusinessRuleException("The smallest order cannot be more than the quantity");
        }
        listing.setVariety(trimmed(dto.variety()));
        listing.setQuantity(dto.quantity());
        listing.setMinOrderQuantity(dto.minOrderQuantity());
        listing.setPrice(dto.price());
        listing.setNegotiable(dto.negotiable());
        listing.setGrade(dto.grade());
        listing.setMoisture(dto.moisture());
        listing.setOrganic(dto.organic());
        listing.setHarvestDate(dto.harvestDate());
        listing.setAvailableFrom(dto.availableFrom());
        listing.setDescription(trimmed(dto.description()));
        if (dto.villageId() != null || listing.getVillage() == null) {
            setPlace(listing, dto.villageId() != null
                    ? villageRepository.findById(dto.villageId())
                            .orElseThrow(() -> new ResourceNotFoundException("Village not found"))
                    : farmerAccessService.requireFarmer(userId).getVillage());
        }
    }

    private void setPlace(MarketListing listing, Village village) {
        if (village == null) {
            throw new BusinessRuleException("Please choose the village where the crop is");
        }
        District district = village.getSubDistrict().getDistrict();
        listing.setVillage(village);
        listing.setDistrict(district);
        listing.setState(district.getState());
    }

    private static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    @Transactional
    public void setStatus(UUID userId, UUID listingId, ListingStatus status) {
        MarketListing listing = lockOwn(userId, listingId);
        if (listing.getStatus() == ListingStatus.CLOSED && status != ListingStatus.CLOSED) {
            throw new BusinessRuleException("This listing is closed");
        }
        listing.setStatus(status);
    }

    @Transactional
    public void requestInspection(UUID userId, UUID listingId) {
        MarketListing listing = lockOwn(userId, listingId);
        if (listing.getInspectionStatus() == InspectionStatus.REQUESTED
                || listing.getInspectionStatus() == InspectionStatus.PASSED) {
            throw new BusinessRuleException("An inspection is already requested or done");
        }
        listing.setInspectionStatus(InspectionStatus.REQUESTED);
    }

    @Transactional(readOnly = true)
    public PageDTO<ListingDTO> getMine(UUID userId, List<ListingStatus> status, int page) {
        List<ListingStatus> wanted = EnumFilter.orAll(status, ListingStatus.class);
        Specification<MarketListing> mine = (l, q, cb) -> cb.and(
                cb.equal(l.get("seller").get("userId"), userId), l.get("status").in(wanted));
        return toPage(listingRepository.findAll(mine,
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    /** What others have on sale. Every filter is optional. */
    @Transactional(readOnly = true)
    public PageDTO<ListingDTO> search(UUID userId, UUID cropId, UUID stateId, UUID districtId, QualityGrade minGrade,
                                      boolean organic, boolean inspected, ListingSort sort, int page) {
        Specification<MarketListing> filter = (l, q, cb) -> {
            var all = new ArrayList<>(List.of(
                    cb.equal(l.get("status"), ListingStatus.ACTIVE),
                    cb.greaterThan(l.get("quantity"), BigDecimal.ZERO),
                    cb.notEqual(l.get("seller").get("userId"), userId)));
            if (cropId != null) all.add(cb.equal(l.get("crop").get("id"), cropId));
            if (stateId != null) all.add(cb.equal(l.get("state").get("id"), stateId));
            if (districtId != null) all.add(cb.equal(l.get("district").get("id"), districtId));
            if (minGrade != null) all.add(l.get("grade").in(atLeast(minGrade)));
            if (organic) all.add(cb.isTrue(l.get("organic")));
            if (inspected) all.add(cb.equal(l.get("inspectionStatus"), InspectionStatus.PASSED));
            return cb.and(all.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        return toPage(listingRepository.findAll(filter, PageRequest.of(page, PAGE_SIZE, order(sort))));
    }

    /** The grade and every better one. A comes first. */
    static List<QualityGrade> atLeast(QualityGrade grade) {
        return Arrays.stream(QualityGrade.values())
                .filter(g -> grade == null || g.compareTo(grade) <= 0)
                .toList();
    }

    private Sort order(ListingSort sort) {
        Sort newest = Sort.by(Sort.Direction.DESC, "createdAt");
        return switch (sort) {
            case NEWEST -> newest;
            case PRICE_LOW -> Sort.by("price").and(newest);
            case PRICE_HIGH -> Sort.by(Sort.Direction.DESC, "price").and(newest);
            case RATING -> Sort.by(Sort.Direction.DESC, "seller.ratingTotal", "seller.ratingCount").and(newest);
        };
    }

    private PageDTO<ListingDTO> toPage(Page<MarketListing> page) {
        Map<UUID, UUID> photos = mapper.firstPhotos(page.getContent());
        return PageDTO.of(page, l -> mapper.toDTO(l, photos.get(l.getId())));
    }

    @Transactional(readOnly = true)
    public ListingDetailDTO getDetail(UUID userId, UUID listingId) {
        MarketListing l = require(listingId);
        List<ListingFileDTO> files = fileRepository.findInfo(List.of(listingId)).stream()
                .map(f -> new ListingFileDTO(f.getId(), f.getKind())).toList();
        List<RatingDTO> ratings = ratingRepository
                .findBySeller_UserIdOrderByCreatedAtDesc(l.getSeller().getUserId(), PageRequest.of(0, 10))
                .stream().map(RatingDTO::of).toList();
        return new ListingDetailDTO(mapper.toDTO(l), l.getSeller().getUserId().equals(userId), l.getMoisture(),
                l.getHarvestDate(), l.getDescription(), l.getVillage().getId(), l.getVillage().getNameEn(),
                l.getState().getId(), l.getDistrict().getId(), l.getInspectionNote(), l.getInspectedAt(), files,
                priceSuggestionService.mspOf(l.getCrop().getId()).map(CropMsp::getPrice).orElse(null), ratings);
    }

    /** What others have on sale per crop, most first. */
    @Transactional(readOnly = true)
    public List<AvailabilityDTO> getAvailability(UUID userId, UUID stateId, UUID districtId) {
        var rows = listingRepository.findAvailability(userId, stateId, districtId);
        Map<UUID, CropMetaData> crops = cropRepository
                .findAllById(rows.stream().map(MarketListingRepository.CropAvailability::getCropId).toList())
                .stream().collect(Collectors.toMap(CropMetaData::getId, crop -> crop));
        return rows.stream().map(row -> {
            CropMetaData crop = crops.get(row.getCropId());
            return new AvailabilityDTO(crop.getId(), crop.getCropName(), cropNameService.displayName(crop, null),
                    row.getFarmers(), row.getQuantity(), row.getLowest(),
                    row.getAverage().setScale(0, RoundingMode.HALF_UP), row.getHighest());
        }).toList();
    }

    // Files ------------------------------------------------------------------------------------

    @Transactional
    public ListingFileDTO addFile(UUID userId, UUID listingId, ListingFileRequestDTO dto) {
        lockOwn(userId, listingId);
        Integer max = MAX_FILES.get(dto.kind());
        if (max == null) {
            throw new AccessDeniedException("Inspection reports are added by the inspector");
        }
        if (fileRepository.countByListingIdAndKind(listingId, dto.kind()) >= max) {
            throw new BusinessRuleException("No more files can be added");
        }
        return saveFile(listingId, dto.kind(), dto.image());
    }

    ListingFileDTO saveFile(UUID listingId, ListingFileKind kind, String image) {
        MarketListingFile file = new MarketListingFile();
        file.setListingId(listingId);
        file.setKind(kind);
        file.setImage(MarketProfileService.decodeImage(image));
        fileRepository.save(file);
        return new ListingFileDTO(file.getId(), kind);
    }

    @Transactional
    public void deleteFile(UUID userId, UUID listingId, UUID fileId) {
        lockOwn(userId, listingId);
        MarketListingFile file = fileRepository.findById(fileId)
                .filter(f -> f.getListingId().equals(listingId) && (f.getKind() == ListingFileKind.PHOTO || f.getKind() == ListingFileKind.CERTIFICATE))
                .orElseThrow(() -> new ResourceNotFoundException("File not found"));
        fileRepository.delete(file);
    }

    @Transactional(readOnly = true)
    public ImageDTO getFile(UUID fileId) {
        return fileRepository.findById(fileId)
                .map(file -> new ImageDTO(Base64Image.encode(file.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("File not found"));
    }

    // Shared -----------------------------------------------------------------------------------

    MarketListing require(UUID listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
    }

    private MarketListing lockOwn(UUID userId, UUID listingId) {
        MarketListing listing = listingRepository.lockAll(List.of(listingId)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (!listing.getSeller().getUserId().equals(userId)) {
            throw new AccessDeniedException("This listing belongs to someone else");
        }
        return listing;
    }
}
